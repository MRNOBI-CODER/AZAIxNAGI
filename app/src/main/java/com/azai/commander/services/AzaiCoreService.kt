package com.azai.commander.services

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.sin
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.BatteryManager
import android.os.PowerManager
import android.content.IntentFilter
import kotlin.math.sqrt
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import com.azai.commander.AzaiApp
import com.azai.commander.data.AzaiState
import com.azai.commander.data.AzaiStateBus
import com.azai.commander.data.ChatMessageEntity
import com.azai.commander.live.AudioEngine
import com.azai.commander.live.ElevenLabsClient
import com.azai.commander.live.GeminiLiveClient
import com.azai.commander.tools.AzaiToolExecutor
import com.azai.commander.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.Locale

class AzaiCoreService : LifecycleService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var audioEngine: AudioEngine
    private lateinit var elevenLabs: ElevenLabsClient
    private lateinit var toolExecutor: AzaiToolExecutor
    private lateinit var liveClient: GeminiLiveClient
    private lateinit var overlayManager: AzaiOverlayManager

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var visionJob: Job? = null

    private var wakeRecognizer: SpeechRecognizer? = null
    private var fallbackRecognizer: SpeechRecognizer? = null
    @Volatile private var isFallbackListening = false
    @Volatile private var isStartingSession = false
    @Volatile private var isSleepingDown = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopScreenVision()
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        audioEngine = AudioEngine(serviceScope)
        elevenLabs = ElevenLabsClient(cacheDir)
        toolExecutor = AzaiToolExecutor(this)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("en", "IN")
                try {
                    val bestVoice = tts?.voices
                        ?.filter { v ->
                            (v.locale.language == "en" && v.locale.country == "IN")
                        }
                        ?.sortedWith(
                            compareByDescending<android.speech.tts.Voice> { it.quality }
                                .thenByDescending { it.name.contains("network", ignoreCase = true) || it.name.contains("neural", ignoreCase = true) }
                        )
                        ?.firstOrNull()
                    if (bestVoice != null) tts?.voice = bestVoice
                } catch (_: Exception) {}
                tts?.setPitch(0.98f)
                tts?.setSpeechRate(1.05f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        AzaiStateBus.setState(AzaiState.SPEAKING, "AZAI bol raha hai...")
                    }
                    override fun onDone(utteranceId: String?) {
                        if (liveClient.isSmartFallbackMode) {
                            AzaiStateBus.setState(AzaiState.LISTENING, "Smart Free Mode ON — Bol ya likh bhai!")
                        }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (liveClient.isSmartFallbackMode) {
                            AzaiStateBus.setState(AzaiState.LISTENING, "Smart Free Mode ON — Bol ya likh bhai!")
                        }
                    }
                })
                ttsReady = true
            }
        }

        liveClient = GeminiLiveClient(
            scope = serviceScope,
            audioEngine = audioEngine,
            toolExecutor = toolExecutor,
            onRestReply = { reply -> speakReply(reply) },
            onFallbackActivated = { hadPendingText ->
                if (!hadPendingText) {
                    startFallbackVoiceListen()
                }
            }
        )

        overlayManager = AzaiOverlayManager(this) {
            if (AzaiStateBus.isLiveConnected.value) {
                if (AzaiStateBus.state.value == AzaiState.SPEAKING) {
                    audioEngine.interruptPlayback()
                    try { tts?.stop() } catch (_: Exception) {}
                    AzaiStateBus.setState(AzaiState.LISTENING, "Haan bhai bol...")
                    if (liveClient.isSmartFallbackMode) startFallbackVoiceListen()
                } else if (liveClient.isSmartFallbackMode) {
                    startFallbackVoiceListen()
                } else {
                    stopLiveSession()
                }
            } else {
                startLiveSession()
            }
        }

        serviceScope.launch {
            AzaiApp.instance.preferences.configFlow.collect { cfg ->
                overlayManager.visualStyle = cfg.visualStyle
                if (cfg.floatingOverlayEnabled) overlayManager.show() else overlayManager.hide()
                if (cfg.wakeWordEnabled && !AzaiStateBus.isLiveConnected.value) {
                    startWakeWordStandby()
                } else if (!cfg.wakeWordEnabled) {
                    stopWakeWordStandby()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        startForegroundSafe(withProjection = intent?.action == ACTION_START_VISION)

        when (intent?.action) {
            ACTION_START_STANDBY -> {
                serviceScope.launch {
                    val cfg = AzaiApp.instance.preferences.getConfig()
                    if (cfg.wakeWordEnabled && !AzaiStateBus.isLiveConnected.value) {
                        AzaiStateBus.setState(AzaiState.IDLE, "Silent Standby — Say 'Hey AZAI'")
                        startWakeWordStandby()
                    }
                }
            }
            ACTION_START_LIVE -> {
                if (liveClient.isSmartFallbackMode) {
                    startFallbackVoiceListen()
                } else {
                    startLiveSession()
                }
            }
            ACTION_STOP_LIVE -> {
                if (liveClient.isSmartFallbackMode && !isFallbackListening) {
                    try { tts?.stop() } catch (_: Exception) {}
                    startFallbackVoiceListen()
                } else {
                    stopLiveSession()
                }
            }
            ACTION_TRIGGER_REMINDER -> {
                val rText = intent?.getStringExtra(EXTRA_TEXT).orEmpty().ifBlank { "Scheduled reminder" }
                AzaiStateBus.pushThought("Reminder fired: $rText")
                serviceScope.launch {
                    val name = AzaiApp.instance.preferences.getConfig().userName.ifBlank { "Raj" }
                    val spoken = "$name, reminder: $rText"
                    AzaiApp.instance.database.dao().insertMessage(
                        com.azai.commander.data.ChatMessageEntity(sender = "AZAI", text = "[REMINDER] $rText")
                    )
                    speakWithFallback(spoken)
                }
            }
            ACTION_SEND_TEXT -> {
                val text = intent.getStringExtra(EXTRA_TEXT).orEmpty().trim()
                if (text.isBlank()) return START_STICKY
                if (isSleepPhrase(text)) {
                    enterSleepModeWithFarewell()
                    return START_STICKY
                }
                if (!AzaiStateBus.isLiveConnected.value) {
                    serviceScope.launch(Dispatchers.IO) {
                        val offlineHandled = toolExecutor.tryOfflineCommand(text)
                        if (offlineHandled != null) {
                            AzaiApp.instance.database.dao().insertMessage(
                                ChatMessageEntity(sender = "USER", text = text)
                            )
                            AzaiApp.instance.database.dao().insertMessage(
                                ChatMessageEntity(sender = "AZAI", text = offlineHandled)
                            )
                            speakReply(offlineHandled)
                        } else {
                            AzaiApp.instance.database.dao().insertMessage(
                                ChatMessageEntity(sender = "USER", text = text)
                            )
                            val cfg = AzaiApp.instance.preferences.getConfig()
                            stopWakeWordStandby()
                            liveClient.connect(cfg, initialText = text)
                        }
                    }
                } else {
                    liveClient.sendTextMessage(text)
                }
            }
            ACTION_START_VISION -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode == Activity.RESULT_OK && data != null) {
                    startScreenVision(resultCode, data)
                }
            }
            ACTION_STOP_VISION -> stopScreenVision()
            ACTION_SHOW_OVERLAY -> overlayManager.show()
            ACTION_HIDE_OVERLAY -> overlayManager.hide()
        }
        return START_STICKY
    }

    private fun speakReply(text: String) {
        val clean = text.replace("*", "").replace("#", "").trim()
        if (clean.isBlank()) return
        serviceScope.launch(Dispatchers.IO) {
            val cfg = AzaiApp.instance.preferences.getConfig()
            if (cfg.elevenLabsApiKey.isNotBlank() && cfg.elevenLabsVoiceId.isNotBlank()) {
                AzaiStateBus.setState(AzaiState.SPEAKING, "AZAI bol raha hai...")
                elevenLabs.speak(cfg.elevenLabsApiKey, cfg.elevenLabsVoiceId, clean)
                if (liveClient.isSmartFallbackMode) {
                    AzaiStateBus.setState(AzaiState.LISTENING, "Smart Free Mode ON — Bol ya likh bhai!")
                }
            } else if (ttsReady) {
                mainHandler.post {
                    try {
                        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "azai_${System.currentTimeMillis()}")
                    } catch (_: Exception) {}
                }
            } else if (liveClient.isSmartFallbackMode) {
                AzaiStateBus.setState(AzaiState.LISTENING, "Smart Free Mode ON — Bol ya likh bhai!")
            }
        }
    }

    private fun startFallbackVoiceListen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        mainHandler.post {
            try {
                fallbackRecognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(this)
                fallbackRecognizer = sr
                isFallbackListening = true
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        AzaiStateBus.setState(AzaiState.LISTENING, "Bol bhai, sun raha hoon (Free Voice)...")
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        AzaiStateBus.setState(AzaiState.THINKING, "Samajh raha hoon...")
                    }
                    override fun onError(error: Int) {
                        isFallbackListening = false
                        if (liveClient.isSmartFallbackMode) {
                            AzaiStateBus.setState(AzaiState.LISTENING, "Smart Free Mode ON — Tap ya likh bhai!")
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        isFallbackListening = false
                        val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty().trim()
                        if (heard.isNotEmpty()) {
                            if (isSleepPhrase(heard)) {
                                enterSleepModeWithFarewell()
                            } else {
                                liveClient.sendTextMessage(heard)
                            }
                        } else if (liveClient.isSmartFallbackMode) {
                            AzaiStateBus.setState(AzaiState.LISTENING, "Smart Free Mode ON — Tap ya likh bhai!")
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                }
                muteGoogleBeepBriefly()
                sr.startListening(intent)
            } catch (_: Exception) {}
        }
    }

    private fun stopFallbackVoiceListen() {
        isFallbackListening = false
        mainHandler.post {
            try {
                fallbackRecognizer?.stopListening()
                fallbackRecognizer?.destroy()
            } catch (_: Exception) {}
            fallbackRecognizer = null
        }
    }

    private fun startForegroundSafe(withProjection: Boolean) {
        val notif = buildNotification("AZAI active hai — bolne ke liye ready")
        try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val type = if (withProjection) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    } else {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    }
                    startForeground(NOTIF_ID, notif, type)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && withProjection -> {
                    startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
                }
                else -> startForeground(NOTIF_ID, notif)
            }
        } catch (se: SecurityException) {
            AzaiStateBus.setState(AzaiState.ERROR, "Mic permission de bhai Powers tab se!")
        }
    }

    private fun buildNotification(status: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, AzaiApp.CHANNEL_CORE)
            .setContentTitle("AZAI — Tera Personal Dost")
            .setContentText(status)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    fun startLiveSession() {
        if (isStartingSession || AzaiStateBus.isLiveConnected.value) return
        isStartingSession = true
        isSleepingDown = false
        stopWakeWordStandby()
        serviceScope.launch {
            try {
                val cfg = AzaiApp.instance.preferences.getConfig()
                val name = cfg.userName.ifBlank { "Raj" }
                val isEgo = AzaiStateBus.isEgoistMode.value
                // Fixed signature protocol — no random dialogues, no repeated announcements
                val line = if (isEgo) {
                    "EGOIST OS initialized. Intelligence online. Protocols secured. What's the objective, $name?"
                } else {
                    "AZAI online. Core systems synchronized. Everything is running as expected, $name."
                }

                AzaiStateBus.setState(AzaiState.CONNECTING, "Initializing AZAI core...")
                if (cfg.customBootAudioUri.isNotBlank() && playCustomAudioClipAndWait(cfg.customBootAudioUri)) {
                    liveClient.connect(cfg)
                } else {
                    playSciFiBootChime()
                    delay(620L)
                    val bootPrompt = "Speak this exact startup confirmation ONCE in a calm, intelligent, composed voice, with zero extra words, then wait silently for my command: $line"
                    liveClient.connect(cfg, initialText = bootPrompt)
                }
            } finally {
                isStartingSession = false
            }
        }
    }

    fun enterSleepModeWithFarewell() {
        if (isSleepingDown) return
        isSleepingDown = true
        stopScreenVision()
        stopFallbackVoiceListen()
        val wasLiveStudio = AzaiStateBus.isLiveConnected.value && !liveClient.isSmartFallbackMode
        // Stop mic immediately so no extra words interrupt sign-off
        audioEngine.stopCapture()
        serviceScope.launch {
            try {
                val cfg = AzaiApp.instance.preferences.getConfig()
                val name = cfg.userName.ifBlank { "Raj" }
                val isEgo = AzaiStateBus.isEgoistMode.value
                val line = if (isEgo) {
                    "Objective paused. Core shutting down. Stay focused, $name. EGOIST OS offline."
                } else {
                    "Active processes suspended. Core entering silent standby. AZAI signing off, $name."
                }

                AzaiStateBus.setState(AzaiState.SPEAKING, line)
                if (cfg.customShutdownAudioUri.isNotBlank()) {
                    liveClient.disconnect()
                    playCustomAudioClipAndWait(cfg.customShutdownAudioUri)
                } else if (wasLiveStudio) {
                    liveClient.sendTextMessage("Speak this exact sign-off ONCE in a calm, composed voice with zero extra words: $line")
                    delay(3800L)
                    liveClient.disconnect()
                    playSciFiShutdownChime()
                    delay(680L)
                } else {
                    liveClient.disconnect()
                    speakSystemProtocolLine(line, maxWaitMs = 4200L)
                    playSciFiShutdownChime()
                    delay(680L)
                }
                AzaiStateBus.setState(AzaiState.IDLE, "Silent Standby — Say 'Hey AZAI'")
                if (cfg.wakeWordEnabled) startWakeWordStandby()
            } finally {
                isSleepingDown = false
            }
        }
    }

    fun stopLiveSession() {
        stopScreenVision()
        stopFallbackVoiceListen()
        try { tts?.stop() } catch (_: Exception) {}
        liveClient.disconnect()
        AzaiStateBus.setState(AzaiState.IDLE, "Silent Standby — Say 'Hey AZAI'")
        serviceScope.launch {
            val cfg = AzaiApp.instance.preferences.getConfig()
            if (cfg.wakeWordEnabled) startWakeWordStandby()
        }
    }

    /**
     * Speaks ON/OFF system protocol lines with a deeper, composed, cold-premium cadence,
     * then restores normal conversational TTS pitch/rate.
     */
    private suspend fun speakSystemProtocolLine(line: String, maxWaitMs: Long) {
        if (!ttsReady) return
        mainHandler.post {
            try {
                tts?.setPitch(1.0f)
                tts?.setSpeechRate(0.98f)
                val spokenLine = line.replace(Regex("\\bAZAI\\b"), "Azai")
                tts?.speak(spokenLine, TextToSpeech.QUEUE_FLUSH, null, "azai_sys_${System.currentTimeMillis()}")
            } catch (_: Exception) {}
        }
        val started = System.currentTimeMillis()
        delay(400L)
        while (System.currentTimeMillis() - started < maxWaitMs) {
            val speaking = try { tts?.isSpeaking == true } catch (_: Exception) { false }
            if (!speaking) break
            delay(120L)
        }
        mainHandler.post {
            try {
                tts?.setPitch(0.98f)
                tts?.setSpeechRate(1.02f)
            } catch (_: Exception) {}
        }
    }

    /**
     * 3-Stage Cinematic Boot-Up Sound (620ms):
     * Stage 1 (0-240ms): Deep cinematic sub-bass startup swell (95Hz -> 190Hz)
     * Stage 2 (240-440ms): Digital system scan shimmer (380Hz -> 760Hz dual harmonic)
     * Stage 3 (440-620ms): Subtle crisp confirmation chime (880Hz + 1320Hz soft bell decay)
     */
    private suspend fun playCustomAudioClipAndWait(uriString: String): Boolean {
        return try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setDataSource(this, Uri.parse(uriString))
            mp.prepare()
            val durMs = mp.duration.toLong().coerceIn(500L, 12_000L)
            mp.start()
            delay(durMs + 120L)
            try { mp.stop() } catch (_: Exception) {}
            mp.release()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun playSciFiBootChime() {
        serviceScope.launch(Dispatchers.IO) {
            try {
                val sampleRate = 24000
                val totalMs = 620
                val totalSamples = (sampleRate * totalMs) / 1000
                val pcm = ShortArray(totalSamples)
                val s1End = (sampleRate * 240) / 1000
                val s2End = (sampleRate * 440) / 1000

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate.toDouble()
                    val sample: Double = when {
                        i < s1End -> {
                            val p = i.toDouble() / s1End.toDouble()
                            val freq = 95.0 + (95.0 * p)
                            val env = (if (p < 0.25) p / 0.25 else 1.0) * (1.0 - 0.15 * p)
                            (sin(2.0 * PI * freq * t) * 0.75 + sin(2.0 * PI * freq * 2.0 * t) * 0.25) * env * 0.30
                        }
                        i < s2End -> {
                            val p = (i - s1End).toDouble() / (s2End - s1End).toDouble()
                            val freq = 380.0 + (380.0 * p)
                            val pulse = 0.75 + 0.25 * sin(2.0 * PI * 28.0 * t)
                            val env = (if (p < 0.15) p / 0.15 else if (p > 0.85) (1.0 - p) / 0.15 else 1.0)
                            (sin(2.0 * PI * freq * t) * 0.68 + sin(2.0 * PI * freq * 1.5 * t) * 0.32) * pulse * env * 0.22
                        }
                        else -> {
                            val p = (i - s2End).toDouble() / (totalSamples - s2End).toDouble()
                            val env = (if (p < 0.08) p / 0.08 else (1.0 - p) * (1.0 - p))
                            (sin(2.0 * PI * 880.0 * t) * 0.65 + sin(2.0 * PI * 1320.0 * t) * 0.35) * env * 0.24
                        }
                    }
                    pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                playStaticPcm(pcm, sampleRate, totalMs.toLong())
            } catch (_: Exception) {}
        }
    }

    /**
     * 3-Stage Cinematic Power-Down Sound (650ms):
     * Stage 1 (0-280ms): Smooth descending sci-fi tone (660Hz -> 330Hz)
     * Stage 2 (280-500ms): Fading digital pulse (330Hz -> 165Hz)
     * Stage 3 (500-650ms): Smooth exponential fade into complete silence
     */
    private fun playSciFiShutdownChime() {
        serviceScope.launch(Dispatchers.IO) {
            try {
                val sampleRate = 24000
                val totalMs = 650
                val totalSamples = (sampleRate * totalMs) / 1000
                val pcm = ShortArray(totalSamples)
                val s1End = (sampleRate * 280) / 1000
                val s2End = (sampleRate * 500) / 1000

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate.toDouble()
                    val sample: Double = when {
                        i < s1End -> {
                            val p = i.toDouble() / s1End.toDouble()
                            val freq = 660.0 - (330.0 * p)
                            val env = (if (p < 0.12) p / 0.12 else 1.0 - 0.2 * p)
                            (sin(2.0 * PI * freq * t) * 0.72 + sin(2.0 * PI * freq * 1.5 * t) * 0.28) * env * 0.26
                        }
                        i < s2End -> {
                            val p = (i - s1End).toDouble() / (s2End - s1End).toDouble()
                            val freq = 330.0 - (165.0 * p)
                            val pulse = 0.65 + 0.35 * sin(2.0 * PI * 18.0 * t)
                            val env = 0.8 * (1.0 - 0.5 * p)
                            (sin(2.0 * PI * freq * t) * 0.80 + sin(2.0 * PI * freq * 2.0 * t) * 0.20) * pulse * env * 0.22
                        }
                        else -> {
                            val p = (i - s2End).toDouble() / (totalSamples - s2End).toDouble()
                            val freq = 165.0 - (65.0 * p)
                            val env = (1.0 - p) * (1.0 - p)
                            sin(2.0 * PI * freq * t) * env * 0.14
                        }
                    }
                    pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                playStaticPcm(pcm, sampleRate, totalMs.toLong())
            } catch (_: Exception) {}
        }
    }

    private suspend fun playStaticPcm(pcm: ShortArray, sampleRate: Int, durationMs: Long) {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        delay(durationMs + 100L)
        track.stop()
        track.release()
    }

    /**
     * Safely silences Android Google SpeechRecognizer's start beep on Android 15:
     * Never unmutes a stream the user already had muted, and catches DND SecurityExceptions safely.
     */
    private fun muteGoogleBeepBriefly() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val notifWasMuted = am.isStreamMute(AudioManager.STREAM_NOTIFICATION)
            val sysWasMuted = am.isStreamMute(AudioManager.STREAM_SYSTEM)
            val musicWasMuted = am.isStreamMute(AudioManager.STREAM_MUSIC)
            val shouldMuteMusic = !musicWasMuted && AzaiStateBus.state.value != AzaiState.SPEAKING
            if (!notifWasMuted) {
                runCatching { am.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_MUTE, 0) }
            }
            if (!sysWasMuted) {
                runCatching { am.adjustStreamVolume(AudioManager.STREAM_SYSTEM, AudioManager.ADJUST_MUTE, 0) }
            }
            if (shouldMuteMusic) {
                runCatching { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0) }
            }
            mainHandler.postDelayed({
                if (!notifWasMuted) {
                    runCatching { am.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_UNMUTE, 0) }
                }
                if (!sysWasMuted) {
                    runCatching { am.adjustStreamVolume(AudioManager.STREAM_SYSTEM, AudioManager.ADJUST_UNMUTE, 0) }
                }
                if (shouldMuteMusic) {
                    runCatching { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0) }
                }
            }, 450L)
        } catch (_: Exception) {}
    }

    private var sensorManager: SensorManager? = null
    private var antiTheftListener: SensorEventListener? = null
    @Volatile private var antiTheftArmed: Boolean = false
    private var lastSirenTriggerMs: Long = 0L

    fun enrollOwnerVoiceprint(onResult: (Boolean, String) -> Unit) {
        audioEngine.enrollOwnerVoice(3000L) { profile ->
            serviceScope.launch {
                if (profile != null) {
                    AzaiApp.instance.preferences.update {
                        it.copy(ownerVoiceProfile = profile, ownerVoiceLockEnabled = true)
                    }
                    onResult(true, "Owner Voiceprint locked! Ab AZAI sirf aapki awaaz pe focus karega.")
                } else {
                    onResult(false, "Voice sample clear nahi mila — mic ke paas 3 sec bol kar dobara try kar.")
                }
            }
        }
    }

    fun setAntiTheftGuard(armed: Boolean): String {
        antiTheftArmed = armed
        if (!armed) {
            antiTheftListener?.let { sensorManager?.unregisterListener(it) }
            antiTheftListener = null
            serviceScope.launch { AzaiApp.instance.preferences.update { it.copy(antiTheftGuardEnabled = false) } }
            return "Anti-Theft Siren Guard DISARMED."
        }
        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return "[FAILED] Accelerometer sensor unavailable on this device."
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return "[FAILED] Accelerometer sensor not found."
        sensorManager = sm
        antiTheftListener?.let { sm.unregisterListener(it) }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (!antiTheftArmed) return
                val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
                val gForce = sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (gForce > 1.38 && now - lastSirenTriggerMs > 8000L) {
                    lastSirenTriggerMs = now
                    triggerAntiTheftSiren()
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        antiTheftListener = listener
        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_NORMAL)
        serviceScope.launch { AzaiApp.instance.preferences.update { it.copy(antiTheftGuardEnabled = true) } }
        return "Anti-Theft Siren Guard ARMED. Motion detected hone par siren aur alert trigger hoga."
    }

    private fun triggerAntiTheftSiren() {
        AzaiAccessibilityService.instance?.wakeScreen()
        serviceScope.launch(Dispatchers.IO) {
            try {
                val sr = 24000
                val samples = sr * 2
                val pcm = ShortArray(samples)
                for (i in 0 until samples) {
                    val t = i.toDouble() / sr
                    val freq = if (((t * 4).toInt() % 2) == 0) 1180.0 else 860.0
                    pcm[i] = (sin(2.0 * PI * freq * t) * 28000.0).toInt().toShort()
                }
                playStaticPcm(pcm, sr, 2000L)
            } catch (_: Exception) {}
        }
        injectPromptFromSystem("ALERT! Anti-Theft Siren Guard triggered — someone picked up or moved the phone! Warn sharply: 'Security alert. Unauthorized movement detected.'")
    }

    fun injectPromptFromSystem(prompt: String) {
        if (AzaiStateBus.isLiveConnected.value) {
            liveClient.sendTextMessage(prompt)
        }
    }

    private fun startScreenVision(resultCode: Int, data: Intent) {
        stopScreenVision()
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = mpm.getMediaProjection(resultCode, data) ?: return

        // REQUIRED on Android 14/15 before createVirtualDisplay!
        projection.registerCallback(projectionCallback, mainHandler)
        mediaProjection = projection

        val dm = resources.displayMetrics
        if (!AzaiStateBus.isLiveConnected.value) {
            startLiveSession()
        }
        // Preserve exact device aspect ratio (e.g. 20:9 Nothing Phone) so AZAI sees 100% of the screen!
        val scale = minOf(1f, 540f / dm.widthPixels.coerceAtLeast(1).toFloat())
        val captureW = ((dm.widthPixels * scale).toInt() / 2) * 2
        val captureH = ((dm.heightPixels * scale).toInt() / 2) * 2

        val reader = ImageReader.newInstance(captureW, captureH, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = projection.createVirtualDisplay(
            "AZAI_Vision",
            captureW, captureH, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface, null, mainHandler
        )

        AzaiStateBus.setScreenVisionOn(true)

        visionJob = serviceScope.launch(Dispatchers.IO) {
            var lastFrameSig = 0L
            var skippedSameFrames = 0
            while (isActive && AzaiStateBus.isScreenVisionOn.value) {
                try {
                    val img = reader.acquireLatestImage()
                    if (img != null) {
                        val plane = img.planes[0]
                        val rowStride = plane.rowStride
                        val pixelStride = plane.pixelStride
                        val rowPadding = rowStride - pixelStride * captureW
                        val bmp = Bitmap.createBitmap(
                            captureW + rowPadding / pixelStride,
                            captureH,
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.copyPixelsFromBuffer(plane.buffer)
                        img.close()

                        val cropped = Bitmap.createBitmap(bmp, 0, 0, captureW, captureH)
                        bmp.recycle()

                        // Battery-Saver Frame Diff: sample 16 pixels to skip identical static frames
                        var sig = 17L
                        val stepX = (captureW / 4).coerceAtLeast(1)
                        val stepY = (captureH / 4).coerceAtLeast(1)
                        for (x in 0 until captureW step stepX) {
                            for (y in 0 until captureH step stepY) {
                                sig = sig * 31L + cropped.getPixel(x, y)
                            }
                        }

                        if (sig != lastFrameSig || skippedSameFrames >= 4) {
                            lastFrameSig = sig
                            skippedSameFrames = 0
                            val baos = ByteArrayOutputStream()
                            cropped.compress(Bitmap.CompressFormat.JPEG, 62, baos)
                            liveClient.sendScreenFrame(baos.toByteArray())
                        } else {
                            skippedSameFrames++
                        }
                        cropped.recycle()
                    }
                } catch (_: Exception) {}
                // v14.0 Smart Battery-Aware Vision Throttling
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                val screenOn = pm?.isInteractive ?: true
                if (!screenOn) {
                    delay(5000L)
                    continue
                }
                val cfg = AzaiApp.instance.preferences.getConfig()
                val bm = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val lvl = bm?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
                val scale = bm?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                val pct = if (scale > 0) (lvl * 100) / scale else 100
                val status = bm?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                val frameDelay = when {
                    pct <= 20 && !charging -> 6500L
                    cfg.batterySaverMode -> 4200L
                    else -> 2400L
                }
                delay(frameDelay)
            }
        }
    }

    private fun stopScreenVision() {
        visionJob?.cancel(); visionJob = null
        virtualDisplay?.release(); virtualDisplay = null
        imageReader?.close(); imageReader = null
        try {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        } catch (_: Exception) {}
        mediaProjection = null
        AzaiStateBus.setScreenVisionOn(false)
    }

    private fun startWakeWordStandby() {
        if (wakeRecognizer != null || !SpeechRecognizer.isRecognitionAvailable(this)) return
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            AzaiStateBus.setWakeWordActive(false)
            return
        }
        AzaiStateBus.setWakeWordActive(true)
        val missed = AzaiReminderManager.popExpiredReminders(this)
        if (missed.isNotEmpty()) {
            val summary = missed.joinToString(", ") { it.message }
            AzaiStateBus.pushThought("Missed reminder detected: $summary")
            serviceScope.launch {
                val name = AzaiApp.instance.preferences.getConfig().userName.ifBlank { "Raj" }
                speakWithFallback("$name, jab main band tha tab aapka reminder expire ho gaya tha: $summary")
            }
        }
        mainHandler.post {
            recreateAndStartWakeRecognizer()
        }
    }

    private fun recreateAndStartWakeRecognizer() {
        if (!AzaiStateBus.isWakeWordActive.value || AzaiStateBus.isLiveConnected.value || isStartingSession) return
        try {
            wakeRecognizer?.cancel()
            wakeRecognizer?.destroy()
        } catch (_: Exception) {}
        wakeRecognizer = null

        try {
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            wakeRecognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    if (!AzaiStateBus.isWakeWordActive.value || AzaiStateBus.isLiveConnected.value || isStartingSession) return
                    val delayMs = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> 1600L
                        SpeechRecognizer.ERROR_AUDIO -> 3000L
                        else -> 900L
                    }
                    mainHandler.postDelayed({
                        if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT) {
                            recreateAndStartWakeRecognizer()
                        } else {
                            listenOnceForWakeWord()
                        }
                    }, delayMs)
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val heard = matches.joinToString(" ").lowercase()
                    if (isWakePhrase(heard)) {
                        vibrateWakeCue()
                        startLiveSession()
                    } else if (AzaiStateBus.isWakeWordActive.value && !AzaiStateBus.isLiveConnected.value) {
                        mainHandler.postDelayed({ listenOnceForWakeWord() }, 700L)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.joinToString(" ")?.lowercase().orEmpty()
                    if (isWakePhrase(partial)) {
                        vibrateWakeCue()
                        startLiveSession()
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            listenOnceForWakeWord()
        } catch (_: Exception) {
            AzaiStateBus.setWakeWordActive(false)
        }
    }

    private fun isWakePhrase(raw: String): Boolean {
        val t = raw.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").replace(Regex("\\s+"), " ").trim()
        if (t.isBlank()) return false
        val triggers = listOf(
            "hey azai", "sun azai", "azai", "azaai", "azay", "azhai", "aajai", "a jai", "a z a i",
            "ajay", "aaj aayi", "a jaaye", "asai", "azai azai",
            "hey ajay", "sun ajay", "oye azai", "azai sun", "ajay sun",
            "hello azai", "hi azai", "ok azai", "yo azai", "azai on", "system on",
            "utho azai", "jaag ja", "hey nagi", "sun nagi", "nagi",
            "अज़ाई", "अजाय", "अजय", "नागी", "हे अज़ाई", "सुन अज़ाई"
        )
        return triggers.any { t.contains(it) }
    }

    fun isSleepPhrase(raw: String): Boolean {
        val t = raw.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").replace(Regex("\\s+"), " ").trim()
        if (t.isBlank()) return false
        val phraseTriggers = listOf(
            "system off", "azai off", "off ho ja", "off ho jaa", "off ho",
            "so ja", "so jao", "jaa ab soja", "ja ab soja", "jaa ab so ja", "ja ab so ja",
            "azai jaa ab", "azai ja ab", "azai soja", "azai so ja", "soja azai", "so ja azai",
            "soja bhai", "so ja bhai", "band ho ja", "band ho", "band kar de", "band kar",
            "go to sleep", "sleep mode", "standby mode", "shut down", "power down",
            "bye azai", "goodbye azai", "good bye", "good night", "bye bye",
            "अज़ाई बंद", "सो जा", "सो जाओ", "बंद हो जा", "सिस्टम ऑफ", "ऑफ हो जा", "बाय"
        )
        if (phraseTriggers.any { t.contains(it) }) return true
        // Smart word-boundary match so "soja", "bye", "byee", "goodbye", "shutdown" trigger cleanly
        // without false-triggering on words like "by the way", "buy", or "nearby"
        val wordBoundaryRegex = Regex("\\b(soja|sojao|bye+|goodbye|shutdown|standby)\\b")
        return wordBoundaryRegex.containsMatchIn(t)
    }

    private fun vibrateWakeCue() {
        try {
            @Suppress("DEPRECATION")
            val vib = getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(android.os.VibrationEffect.createOneShot(45L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(45L)
            }
        } catch (_: Exception) {}
    }

    private fun listenOnceForWakeWord() {
        if (!AzaiStateBus.isWakeWordActive.value || AzaiStateBus.isLiveConnected.value || isStartingSession) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 60000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 60000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15000L)
        }
        try {
            muteGoogleBeepBriefly()
            wakeRecognizer?.startListening(intent)
        } catch (_: Exception) {}
    }

    private fun stopWakeWordStandby() {
        AzaiStateBus.setWakeWordActive(false)
        mainHandler.post {
            try {
                wakeRecognizer?.stopListening()
                wakeRecognizer?.destroy()
            } catch (_: Exception) {}
            wakeRecognizer = null
        }
    }

    override fun onDestroy() {
        stopWakeWordStandby()
        stopFallbackVoiceListen()
        stopScreenVision()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {}
        liveClient.disconnect()
        overlayManager.hide()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    companion object {
        const val NOTIF_ID = 1001
        const val ACTION_START_STANDBY = "com.azai.ACTION_START_STANDBY"
        const val ACTION_START_LIVE = "com.azai.ACTION_START_LIVE"
        const val ACTION_STOP_LIVE = "com.azai.ACTION_STOP_LIVE"
        const val ACTION_SEND_TEXT = "com.azai.ACTION_SEND_TEXT"
        const val ACTION_TRIGGER_REMINDER = "com.azai.ACTION_TRIGGER_REMINDER"
        const val ACTION_START_VISION = "com.azai.ACTION_START_VISION"
        const val ACTION_STOP_VISION = "com.azai.ACTION_STOP_VISION"
        const val ACTION_SHOW_OVERLAY = "com.azai.ACTION_SHOW_OVERLAY"
        const val ACTION_HIDE_OVERLAY = "com.azai.ACTION_HIDE_OVERLAY"

        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        @Volatile
        var instance: AzaiCoreService? = null
            private set
    }
}
