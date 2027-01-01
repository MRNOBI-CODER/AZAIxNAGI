package com.azai.commander.live

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import com.azai.commander.AzaiApp
import com.azai.commander.data.AzaiState
import com.azai.commander.data.AzaiStateBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Studio-grade full-duplex PCM audio engine for Gemini Multimodal Live API:
 * - Input:  16 kHz, 16-bit LE mono PCM (hardware AEC + Noise Suppressor)
 * - Output: 24 kHz, 16-bit LE mono PCM routed to MAIN LOUDSPEAKER (USAGE_MEDIA + LoudnessEnhancer)
 *           so voice never gets stuck in the quiet earpiece speaker (auto-routes to BT/headset if connected)
 * - Instant Barge-In: drains playback queue & flushes AudioTrack in <20ms when user interrupts
 */
class AudioEngine(private val scope: CoroutineScope) {

    private var audioRecord: AudioRecord? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var captureJob: Job? = null

    private var audioTrack: AudioTrack? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var playbackQueue = Channel<ByteArray>(Channel.UNLIMITED)
    private var playbackJob: Job? = null
    private val playbackLock = Any()

    @Volatile
    var isMuted: Boolean = false

    private fun getAudioManager(): AudioManager? =
        AzaiApp.instance.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private fun hasExternalAudioDevice(am: AudioManager): Boolean {
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.any { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE -> true
                else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
        }
    }

    private fun routeToMainSpeaker() {
        try {
            val am = getAudioManager() ?: return
            if (hasExternalAudioDevice(am)) return
            am.mode = AudioManager.MODE_NORMAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val speaker = am.availableCommunicationDevices
                    .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                if (speaker != null) {
                    am.setCommunicationDevice(speaker)
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = true
            }
        } catch (_: Exception) {}
    }

    private fun restoreAudioRouting() {
        try {
            val am = getAudioManager() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            am.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {}
    }

    @SuppressLint("MissingPermission")
    fun startCapture(onPcmChunk: (ByteArray) -> Unit) {
        stopCapture()

        try {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3200)

            val record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                AzaiStateBus.setState(AzaiState.ERROR, "Mic initialize nahi hua — Powers tab se Mic permission de bhai!")
                return
            }

            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                ns = NoiseSuppressor.create(record.audioSessionId)?.apply { enabled = true }
            }

            audioRecord = record
            record.startRecording()

            captureJob = scope.launch(Dispatchers.IO) {
                val buffer = ByteArray(3200) // 100ms chunks at 16kHz 16-bit mono
                var cachedProfile: FloatArray? = null
                var cachedLockOn = false
                var cachedStrict = false
                var lastCfgCheckMs = 0L
                while (isActive && record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0 && !isMuted) {
                        val chunk = buffer.copyOf(read)
                        val level = computeRmsLevel(chunk)
                        AzaiStateBus.setAudioLevel(level)
                        val now = System.currentTimeMillis()
                        if (now - lastCfgCheckMs > 3000L) {
                            lastCfgCheckMs = now
                            try {
                                val cfg = com.azai.commander.AzaiApp.instance.preferences.getConfig()
                                cachedLockOn = cfg.ownerVoiceLockEnabled
                                cachedStrict = cfg.ownerVoiceStrictMode
                                cachedProfile = OwnerVoiceLock.parseProfile(cfg.ownerVoiceProfile)
                            } catch (_: Exception) {}
                        }
                        // v14.1: Continuous PCM with optional Owner Voice Lock attenuation for non-owner chatter
                        val profile = cachedProfile
                        if (cachedLockOn && profile != null && !OwnerVoiceLock.isOwnerSpeech(chunk, level, profile, cachedStrict)) {
                            onPcmChunk(OwnerVoiceLock.attenuateNonOwner(chunk))
                        } else {
                            onPcmChunk(chunk)
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            AzaiStateBus.setState(AzaiState.ERROR, "Mic permission missing hai — Powers tab se enable kar!")
        } catch (e: Exception) {
            AzaiStateBus.setState(AzaiState.ERROR, "Audio capture error: ${e.localizedMessage}")
        }
    }

    fun enrollOwnerVoice(durationMs: Long = 3000L, onComplete: (String?) -> Unit) {
        scope.launch(Dispatchers.IO) {
            var rec: AudioRecord? = null
            try {
                val minBuf = AudioRecord.getMinBufferSize(
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                rec = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf * 2, 6400)
                )
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    rec.release()
                    onComplete(null)
                    return@launch
                }
                rec.startRecording()
                val chunks = mutableListOf<ByteArray>()
                val buf = ByteArray(3200)
                val endAt = System.currentTimeMillis() + durationMs
                while (System.currentTimeMillis() < endAt) {
                    val r = rec.read(buf, 0, buf.size)
                    if (r > 0) chunks.add(buf.copyOf(r))
                }
                rec.stop()
                rec.release()
                onComplete(OwnerVoiceLock.enrollFromChunks(chunks))
            } catch (_: Exception) {
                try { rec?.release() } catch (_: Exception) {}
                onComplete(null)
            }
        }
    }

    fun stopCapture() {
        captureJob?.cancel()
        captureJob = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null
        aec?.release(); aec = null
        ns?.release(); ns = null
        AzaiStateBus.setAudioLevel(0f)
    }

    fun startPlayback() {
        synchronized(playbackLock) {
            if (audioTrack != null && playbackJob?.isActive == true) return
            routeToMainSpeaker()

            val sampleRate = 24000
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(9600)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf * 3)
                .build()

            try {
                track.setVolume(AudioTrack.getMaxVolume())
            } catch (_: Exception) {}

            try {
                loudnessEnhancer?.release()
                loudnessEnhancer = LoudnessEnhancer(track.audioSessionId).apply {
                    setTargetGain(350) // +3.5 dB clean echo-safe loudspeaker boost
                    enabled = true
                }
            } catch (_: Exception) {
                loudnessEnhancer = null
            }

            track.play()
            audioTrack = track
            playbackQueue = Channel(Channel.UNLIMITED)

            playbackJob = scope.launch(Dispatchers.IO) {
                for (pcmBytes in playbackQueue) {
                    if (!isActive) break
                    AzaiStateBus.setAudioLevel(computeRmsLevel(pcmBytes))
                    try {
                        audioTrack?.write(pcmBytes, 0, pcmBytes.size, AudioTrack.WRITE_BLOCKING)
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        }
    }

    fun playPcm24k(pcmBytes: ByteArray) {
        if (audioTrack == null) startPlayback()
        playbackQueue.trySend(pcmBytes)
    }

    /** Instant barge-in: drains queued audio chunks and flushes hardware AudioTrack */
    fun interruptPlayback() {
        synchronized(playbackLock) {
            while (playbackQueue.tryReceive().isSuccess) {
                // Drain pending chunks immediately
            }
            try {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.play()
            } catch (_: Exception) {}
        }
    }

    fun stopPlayback() {
        synchronized(playbackLock) {
            playbackJob?.cancel()
            playbackJob = null
            playbackQueue.close()
            try {
                loudnessEnhancer?.release()
            } catch (_: Exception) {}
            loudnessEnhancer = null
            try {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.stop()
                audioTrack?.release()
            } catch (_: Exception) {}
            audioTrack = null
            restoreAudioRouting()
        }
    }

    fun releaseAll() {
        stopCapture()
        stopPlayback()
    }

    private fun computeRmsLevel(pcm16Le: ByteArray): Float {
        if (pcm16Le.size < 2) return 0f
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < pcm16Le.size) {
            val sample = (pcm16Le[i].toInt() and 0xFF) or (pcm16Le[i + 1].toInt() shl 8)
            val signed = if (sample >= 32768) sample - 65536 else sample
            sum += (signed * signed).toDouble()
            count++
            i += 2
        }
        val rms = sqrt(sum / count.coerceAtLeast(1))
        return (rms / 6000.0).toFloat().coerceIn(0f, 1f)
    }
}
