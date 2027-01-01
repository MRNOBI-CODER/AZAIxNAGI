package com.azai.commander.live

import android.util.Base64
import com.azai.commander.AzaiApp
import com.azai.commander.data.AzaiConfig
import com.azai.commander.data.AzaiState
import com.azai.commander.data.AzaiStateBus
import com.azai.commander.data.ChatMessageEntity
import com.azai.commander.services.AzaiCoreService
import com.azai.commander.tools.AzaiToolExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiLiveClient(
    private val scope: CoroutineScope,
    private val audioEngine: AudioEngine,
    private val toolExecutor: AzaiToolExecutor,
    private val onRestReply: (String) -> Unit = {},
    private val onFallbackActivated: (Boolean) -> Unit = {}
) {
    private val wsHttpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(45, TimeUnit.SECONDS)
        .build()

    private val restHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var lastConfig: AzaiConfig? = null
    private var reconnectJob: Job? = null
    private var idleSleepJob: Job? = null
    @Volatile private var lastActivityMs: Long = System.currentTimeMillis()
    private var reconnectAttempts = 0
    private var triedLiveModelFallback = false

    @Volatile
    private var userRequestedStop = false

    @Volatile
    private var isSetupComplete = false

    @Volatile
    var isSmartFallbackMode: Boolean = false
        private set

    @Volatile
    private var pendingTextToSend: String? = null

    private val userTranscriptBuffer = StringBuilder()
    private val azaiTranscriptBuffer = StringBuilder()
    private val restHistory = mutableListOf<JSONObject>()

    private val restFallbackModels = listOf(
        "gemini-2.5-flash-lite",
        "gemini-3.5-flash-lite",
        "gemini-helium"
    )

    fun connect(config: AzaiConfig, initialText: String? = null) {
        val cleanKey = config.geminiApiKey.trim()
        if (cleanKey.isBlank()) {
            AzaiStateBus.setState(AzaiState.ERROR, "Settings mein Gemini API Key daal bhai!")
            return
        }

        if (!initialText.isNullOrBlank()) {
            pendingTextToSend = initialText.trim()
        }

        lastConfig = config
        userRequestedStop = false
        triedLiveModelFallback = false
        isSmartFallbackMode = false
        idleSleepJob?.cancel()
        reconnectJob?.cancel()
        connectWebSocketInternal(config, config.modelName)
    }

    private fun connectWebSocketInternal(config: AzaiConfig, modelToUse: String) {
        val cleanKey = config.geminiApiKey.trim()
        closeSocketOnly()
        AzaiStateBus.setState(AzaiState.CONNECTING, "AZAI connect ho raha hai...")

        val rawBase = config.customApiBaseUrl.trim().trimEnd('/')
        val wsBase = when {
            rawBase.isBlank() -> "wss://generativelanguage.googleapis.com"
            rawBase.startsWith("https://") -> "wss://" + rawBase.removePrefix("https://")
            rawBase.startsWith("http://") -> "ws://" + rawBase.removePrefix("http://")
            else -> rawBase
        }
        val wsUrl =
            "$wsBase/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$cleanKey"

        val request = Request.Builder().url(wsUrl).build()
        webSocket = wsHttpClient.newWebSocket(request, object : WebSocketListener() {

            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempts = 0
                scope.launch(Dispatchers.IO) {
                    try {
                        val dao = AzaiApp.instance.database.dao()
                        val memories = dao.getRecentMemories(80)
                        val recentChats = dao.getRecentMessages(12)
                        val basePrompt = AzaiPersona.buildSystemPrompt(config.userName, memories, recentChats)
                        val systemPrompt = if (AzaiStateBus.thinkDeeperMode.value) {
                            "$basePrompt\n\n[THINK DEEPER PROTOCOL ACTIVE]: Analyze complex questions step-by-step internally before answering with ultra-sharp, structured precision."
                        } else basePrompt

                        val setupJson = JSONObject().put(
                            "setup",
                            JSONObject()
                                .put("model", "models/$modelToUse")
                                .put(
                                    "generationConfig",
                                    JSONObject()
                                        .put("temperature", 0.82)
                                        .put("responseModalities", JSONArray().put("AUDIO"))
                                        .put(
                                            "speechConfig",
                                            JSONObject().put(
                                                "voiceConfig",
                                                JSONObject().put(
                                                    "prebuiltVoiceConfig",
                                                    JSONObject().put("voiceName", config.voiceName)
                                                )
                                            )
                                        )
                                )
                                .put("inputAudioTranscription", JSONObject())
                                .put("outputAudioTranscription", JSONObject())
                                .put(
                                    "systemInstruction",
                                    JSONObject().put(
                                        "parts",
                                        JSONArray().put(JSONObject().put("text", systemPrompt))
                                    )
                                )
                                .put("tools", AzaiPersona.buildToolsJson(config.googleSearchEnabled))
                        )
                        webSocket.send(setupJson.toString())
                    } catch (e: Exception) {
                        AzaiStateBus.setState(AzaiState.ERROR, "Setup error: ${e.localizedMessage}")
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerMessage(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                handleServerMessage(bytes.utf8())
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                isSetupComplete = false
                audioEngine.releaseAll()
                if (isSmartFallbackMode) return
                AzaiStateBus.setLiveConnected(false)

                if (!userRequestedStop && reconnectAttempts < 2 && lastConfig != null) {
                    reconnectAttempts++
                    val waitMs = reconnectAttempts * 1500L
                    AzaiStateBus.setState(AzaiState.CONNECTING, "Network blip — reconnect ($reconnectAttempts/2)...")
                    reconnectJob = scope.launch {
                        delay(waitMs)
                        if (!userRequestedStop && !isSmartFallbackMode) {
                            lastConfig?.let { connectWebSocketInternal(it, modelToUse) }
                        }
                    }
                } else if (!userRequestedStop && lastConfig != null) {
                    activateSmartFallback()
                } else {
                    AzaiStateBus.setState(
                        AzaiState.ERROR,
                        "Connection toot gaya: ${t.localizedMessage ?: "API Key ya network check kar"}"
                    )
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (userRequestedStop || isSmartFallbackMode) return
                val lower = reason.lowercase()
                val isQuotaOrAccess = code == 1011 || code == 1008 ||
                    lower.contains("quota") || lower.contains("billing") || lower.contains("denied")

                if (isQuotaOrAccess) {
                    if (!triedLiveModelFallback && modelToUse != "gemini-live-1") {
                        triedLiveModelFallback = true
                        AzaiStateBus.setState(AzaiState.CONNECTING, "gemini-live-1 try kar raha hoon...")
                        scope.launch {
                            delay(250)
                            if (!userRequestedStop) {
                                lastConfig?.let { connectWebSocketInternal(it, "gemini-live-1") }
                            }
                        }
                    } else {
                        activateSmartFallback()
                    }
                } else {
                    AzaiStateBus.setState(
                        AzaiState.ERROR,
                        "Gemini closed ($code): ${reason.ifBlank { "Model ya API key check kar" }}"
                    )
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                isSetupComplete = false
                audioEngine.releaseAll()
                if (isSmartFallbackMode || triedLiveModelFallback) return
                AzaiStateBus.setLiveConnected(false)
                if (userRequestedStop) {
                    AzaiStateBus.setState(AzaiState.IDLE, "AZAI standby pe hai")
                } else {
                    val lower = reason.lowercase()
                    if (code == 1011 || code == 1008 || lower.contains("quota") || lower.contains("billing")) {
                        activateSmartFallback()
                    } else {
                        AzaiStateBus.setState(
                            AzaiState.ERROR,
                            "Disconnect ($code): ${reason.ifBlank { "Model ya API key check kar" }}"
                        )
                    }
                }
            }
        })
    }

    private fun activateSmartFallback() {
        if (isSmartFallbackMode) return
        isSmartFallbackMode = true
        isSetupComplete = false
        audioEngine.releaseAll()
        try {
            webSocket?.close(1000, "Switching to Smart Free Mode")
        } catch (_: Exception) {}
        webSocket = null

        AzaiStateBus.setLiveConnected(true)
        AzaiStateBus.setState(AzaiState.LISTENING, "Smart Free Mode ON — Bol ya likh bhai!")

        val queued = pendingTextToSend
        pendingTextToSend = null
        val hadPendingText = !queued.isNullOrBlank()
        onFallbackActivated(hadPendingText)
        if (!queued.isNullOrBlank()) {
            sendViaRest(queued)
        }
    }

    private fun handleServerMessage(rawJson: String) {
        try {
            val json = JSONObject(rawJson)

            if (json.has("setupComplete")) {
                isSetupComplete = true
                isSmartFallbackMode = false
                AzaiStateBus.setLiveConnected(true)
                AzaiStateBus.setState(AzaiState.LISTENING, "Bol bhai, sun raha hoon...")
                touchActivity()
                startIdleBatteryGuard()
                audioEngine.startPlayback()
                audioEngine.startCapture { pcmChunk ->
                    sendAudioChunk(pcmChunk)
                }
                pendingTextToSend?.let { queued ->
                    pendingTextToSend = null
                    sendRealtimeTextOnly(queued)
                }
                return
            }

            val serverContent = json.optJSONObject("serverContent")
            if (serverContent != null) {
                val inTrans = serverContent.optJSONObject("inputTranscription")?.optString("text").orEmpty()
                if (inTrans.isNotEmpty()) {
                    touchActivity()
                    userTranscriptBuffer.append(inTrans)
                    val combinedHeard = userTranscriptBuffer.toString().trim()
                    if (AzaiCoreService.instance?.isSleepPhrase(combinedHeard) == true) {
                        userTranscriptBuffer.clear()
                        AzaiCoreService.instance?.enterSleepModeWithFarewell()
                        return
                    }
                    val heardLow = combinedHeard.lowercase()
                    if (heardLow.contains("egoist mode on") || heardLow.contains("egoist mode mein") || heardLow.contains("egoist mode me") || heardLow.contains("egoist ban") || heardLow.contains("sukuna mode")) {
                        if (!AzaiStateBus.isEgoistMode.value) {
                            AzaiStateBus.setEgoistMode(true)
                        }
                    } else if (heardLow.contains("normal mode") || heardLow.contains("chill mode") || heardLow.contains("egoist band")) {
                        if (AzaiStateBus.isEgoistMode.value) {
                            AzaiStateBus.setEgoistMode(false)
                        }
                    }
                }

                val outTrans = serverContent.optJSONObject("outputTranscription")?.optString("text").orEmpty()
                if (outTrans.isNotEmpty()) {
                    azaiTranscriptBuffer.append(outTrans)
                }

                if (serverContent.optBoolean("interrupted", false)) {
                    audioEngine.interruptPlayback()
                    flushTranscripts()
                    AzaiStateBus.setState(AzaiState.LISTENING, "Haan bol, sun raha hoon...")
                    return
                }

                val modelTurn = serverContent.optJSONObject("modelTurn")
                val parts = modelTurn?.optJSONArray("parts")
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val part = parts.getJSONObject(i)
                        val inlineData = part.optJSONObject("inlineData")
                        if (inlineData != null) {
                            val mime = inlineData.optString("mimeType")
                            val b64 = inlineData.optString("data")
                            if (mime.startsWith("audio/pcm") && b64.isNotEmpty()) {
                                val pcmBytes = Base64.decode(b64, Base64.DEFAULT)
                                AzaiStateBus.setState(AzaiState.SPEAKING, "AZAI bol raha hai...")
                                audioEngine.playPcm24k(pcmBytes)
                            }
                        }
                        val partText = part.optString("text")
                        if (partText.isNotEmpty() && outTrans.isEmpty()) {
                            azaiTranscriptBuffer.append(partText)
                        }
                    }
                }

                if (serverContent.optBoolean("turnComplete", false)) {
                    flushTranscripts()
                    AzaiStateBus.setState(AzaiState.LISTENING, "Bol bhai, sun raha hoon...")
                }
            }

            val toolCall = json.optJSONObject("toolCall")
            if (toolCall != null) {
                val functionCalls = toolCall.optJSONArray("functionCalls")
                if (functionCalls != null) {
                    scope.launch(Dispatchers.IO) {
                        val responses = JSONArray()
                        for (i in 0 until functionCalls.length()) {
                            val call = functionCalls.getJSONObject(i)
                            val id = call.optString("id")
                            val name = call.optString("name")
                            val args = call.optJSONObject("args") ?: JSONObject()

                            AzaiStateBus.setState(AzaiState.EXECUTING, "Kar raha hoon: $name...")
                            val resultText = toolExecutor.execute(name, args)

                            responses.put(
                                JSONObject()
                                    .put("id", id)
                                    .put("name", name)
                                    .put("response", JSONObject().put("result", resultText))
                            )
                        }
                        val toolRespMsg = JSONObject().put(
                            "toolResponse",
                            JSONObject().put("functionResponses", responses)
                        )
                        webSocket?.send(toolRespMsg.toString())
                        AzaiStateBus.setState(AzaiState.THINKING, "Done, bata raha hoon...")
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun flushTranscripts() {
        val uText = userTranscriptBuffer.toString().trim()
        val aText = azaiTranscriptBuffer.toString().trim()
        userTranscriptBuffer.clear()
        azaiTranscriptBuffer.clear()
        if (uText.isNotEmpty() || aText.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val dao = AzaiApp.instance.database.dao()
                if (uText.isNotEmpty()) dao.insertMessage(ChatMessageEntity(sender = "USER", text = uText))
                if (aText.isNotEmpty()) dao.insertMessage(ChatMessageEntity(sender = "AZAI", text = aText))
            }
        }
    }

    private fun touchActivity() {
        lastActivityMs = System.currentTimeMillis()
    }

    private fun startIdleBatteryGuard() {
        idleSleepJob?.cancel()
        idleSleepJob = scope.launch {
            while (isSetupComplete && !userRequestedStop) {
                delay(30_000L)
                if (System.currentTimeMillis() - lastActivityMs > 180_000L) {
                    disconnect()
                    AzaiStateBus.setState(AzaiState.IDLE, "Battery Saver: 3 min idle — tap karke jaga le bhai!")
                    break
                }
            }
        }
    }

    fun sendAudioChunk(pcm16k: ByteArray) {
        if (!isSetupComplete || isSmartFallbackMode) return
        val b64 = Base64.encodeToString(pcm16k, Base64.NO_WRAP)
        val msg = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "audio",
                JSONObject()
                    .put("data", b64)
                    .put("mimeType", "audio/pcm;rate=16000")
            )
        )
        webSocket?.send(msg.toString())
    }

    fun sendScreenFrame(jpegBytes: ByteArray) {
        if (!isSetupComplete || isSmartFallbackMode) return
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val msg = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "video",
                JSONObject()
                    .put("data", b64)
                    .put("mimeType", "image/jpeg")
            )
        )
        webSocket?.send(msg.toString())
    }

    fun sendTextMessage(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        scope.launch(Dispatchers.IO) {
            AzaiApp.instance.database.dao().insertMessage(
                ChatMessageEntity(sender = "USER", text = clean)
            )
        }
        if (isSmartFallbackMode) {
            sendViaRest(clean)
            return
        }
        if (!isSetupComplete) {
            pendingTextToSend = clean
            return
        }
        sendRealtimeTextOnly(clean)
    }

    private fun sendRealtimeTextOnly(clean: String) {
        val msg = JSONObject().put(
            "realtimeInput",
            JSONObject().put("text", clean)
        )
        webSocket?.send(msg.toString())
        AzaiStateBus.setState(AzaiState.THINKING, "Soch raha hoon...")
    }

    private fun sendViaRest(userText: String) {
        scope.launch(Dispatchers.IO) {
            val cfg = lastConfig ?: AzaiApp.instance.preferences.getConfig()
            val cleanKey = cfg.geminiApiKey.trim()
            if (cleanKey.isBlank()) {
                AzaiStateBus.setState(AzaiState.ERROR, "Settings mein Gemini API Key daal bhai!")
                return@launch
            }

            AzaiStateBus.setState(AzaiState.THINKING, "AZAI soch raha hai...")

            val dao = AzaiApp.instance.database.dao()
            val memories = dao.getRecentMemories(80)
            val recentChats = dao.getRecentMessages(12)
            val basePrompt = AzaiPersona.buildSystemPrompt(cfg.userName, memories, recentChats)
            val systemPrompt = if (AzaiStateBus.thinkDeeperMode.value) {
                "$basePrompt\n\n[THINK DEEPER PROTOCOL ACTIVE]: Analyze complex questions step-by-step internally before answering with ultra-sharp, structured precision."
            } else basePrompt
            val toolsJson = AzaiPersona.buildToolsJson(false)

            synchronized(restHistory) {
                restHistory.add(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userText)))
                )
                while (restHistory.size > 16) {
                    restHistory.removeAt(0)
                }
            }

            var finalReply: String? = null
            var lastError = ""

            for (model in restFallbackModels) {
                val attempt = runRestTurn(cleanKey, model, systemPrompt, toolsJson)
                if (attempt.first != null) {
                    finalReply = attempt.first
                    break
                } else {
                    lastError = attempt.second
                }
            }

            if (!finalReply.isNullOrBlank()) {
                synchronized(restHistory) {
                    restHistory.add(
                        JSONObject()
                            .put("role", "model")
                            .put("parts", JSONArray().put(JSONObject().put("text", finalReply)))
                    )
                }
                AzaiApp.instance.database.dao().insertMessage(
                    ChatMessageEntity(sender = "AZAI", text = finalReply)
                )
                onRestReply(finalReply)
            } else {
                val friendlyErr = if (lastError.contains("429") || lastError.contains("quota", true)) {
                    "Is API key ka pura quota 0 hai — naye Gmail se AI Studio key bana bhai!"
                } else {
                    "AZAI reply error: ${lastError.take(90)}"
                }
                AzaiStateBus.setState(AzaiState.ERROR, friendlyErr)
            }
        }
    }

    private suspend fun runRestTurn(
        apiKey: String,
        model: String,
        systemPrompt: String,
        toolsJson: JSONArray
    ): Pair<String?, String> {
        val rawRestBase = lastConfig?.customApiBaseUrl?.trim()?.trimEnd('/').orEmpty()
        val restBase = if (rawRestBase.isBlank()) "https://generativelanguage.googleapis.com"
        else rawRestBase.replaceFirst(Regex("^wss://"), "https://").replaceFirst(Regex("^ws://"), "http://")
        val url = "$restBase/v1beta/models/$model:generateContent?key=$apiKey"
        val mediaType = "application/json; charset=utf-8".toMediaType()

        repeat(6) {
            val contents = JSONArray()
            synchronized(restHistory) {
                restHistory.forEach { contents.put(it) }
            }

            val bodyJson = JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
                .put("contents", contents)
                .put("tools", toolsJson)

            val req = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody(mediaType))
                .build()

            try {
                restHttpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val errMsg = try {
                            JSONObject(raw).optJSONObject("error")?.optString("message")
                                ?: "HTTP ${resp.code}"
                        } catch (_: Exception) {
                            "HTTP ${resp.code}"
                        }
                        return null to "HTTP ${resp.code}: $errMsg"
                    }

                    val root = JSONObject(raw)
                    val candidates = root.optJSONArray("candidates")
                    val first = candidates?.optJSONObject(0)
                    val content = first?.optJSONObject("content")
                    val parts = content?.optJSONArray("parts") ?: return null to "Empty reply"

                    val textBuilder = StringBuilder()
                    var functionCallObj: JSONObject? = null
                    for (i in 0 until parts.length()) {
                        val p = parts.getJSONObject(i)
                        if (p.has("functionCall")) {
                            functionCallObj = p.getJSONObject("functionCall")
                        }
                        val t = p.optString("text")
                        if (t.isNotEmpty()) textBuilder.append(t)
                    }

                    if (functionCallObj != null) {
                        val fnName = functionCallObj.optString("name")
                        val fnArgs = functionCallObj.optJSONObject("args") ?: JSONObject()
                        AzaiStateBus.setState(AzaiState.EXECUTING, "Kar raha hoon: $fnName...")
                        val toolResult = toolExecutor.execute(fnName, fnArgs)

                        synchronized(restHistory) {
                            restHistory.add(
                                JSONObject()
                                    .put("role", "model")
                                    .put("parts", JSONArray().put(JSONObject().put("functionCall", functionCallObj)))
                            )
                            restHistory.add(
                                JSONObject()
                                    .put("role", "user")
                                    .put(
                                        "parts",
                                        JSONArray().put(
                                            JSONObject().put(
                                                "functionResponse",
                                                JSONObject()
                                                    .put("name", fnName)
                                                    .put("response", JSONObject().put("result", toolResult))
                                            )
                                        )
                                    )
                            )
                        }
                    } else {
                        val finalText = textBuilder.toString().trim()
                        if (finalText.isNotEmpty()) return finalText to ""
                        return null to "Blank text"
                    }
                }
            } catch (e: Exception) {
                return null to (e.localizedMessage ?: "Network error")
            }
        }
        return "Ho gaya bhai!" to ""
    }

    private fun closeSocketOnly() {
        isSetupComplete = false
        audioEngine.releaseAll()
        webSocket?.close(1000, "Reconnect or stop")
        webSocket = null
    }

    fun disconnect() {
        userRequestedStop = true
        isSmartFallbackMode = false
        pendingTextToSend = null
        idleSleepJob?.cancel()
        reconnectJob?.cancel()
        flushTranscripts()
        closeSocketOnly()
        AzaiStateBus.setLiveConnected(false)
        AzaiStateBus.setState(AzaiState.IDLE, "Ready hoon bhai — tap kar ya 'Azai' bol")
    }
}
