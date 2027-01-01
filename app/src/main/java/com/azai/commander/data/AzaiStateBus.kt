package com.azai.commander.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AzaiState {
    IDLE,
    CONNECTING,
    LISTENING,
    THINKING,
    SPEAKING,
    EXECUTING,
    ERROR
}

data class PendingConfirmation(
    val id: String,
    val title: String,
    val description: String,
    val deferred: CompletableDeferred<Boolean>
)

object AzaiStateBus {
    private val _state = MutableStateFlow(AzaiState.IDLE)
    val state: StateFlow<AzaiState> = _state.asStateFlow()

    private val _statusSubtitle = MutableStateFlow("Ready hoon bhai — tap kar ya 'Hey Azai' bol")
    val statusSubtitle: StateFlow<String> = _statusSubtitle.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f) // 0.0f .. 1.0f
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _isLiveConnected = MutableStateFlow(false)
    val isLiveConnected: StateFlow<Boolean> = _isLiveConnected.asStateFlow()

    private val _isScreenVisionOn = MutableStateFlow(false)
    val isScreenVisionOn: StateFlow<Boolean> = _isScreenVisionOn.asStateFlow()

    private val _isOverlayShowing = MutableStateFlow(false)
    val isOverlayShowing: StateFlow<Boolean> = _isOverlayShowing.asStateFlow()

    private val _isWakeWordActive = MutableStateFlow(false)
    val isWakeWordActive: StateFlow<Boolean> = _isWakeWordActive.asStateFlow()

    private val _isEgoistMode = MutableStateFlow(false)
    val isEgoistMode: StateFlow<Boolean> = _isEgoistMode.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _reelsMinutesToday = MutableStateFlow(0)
    val reelsMinutesToday: StateFlow<Int> = _reelsMinutesToday.asStateFlow()

    private val _thinkDeeperMode = MutableStateFlow(false)
    val thinkDeeperMode: StateFlow<Boolean> = _thinkDeeperMode.asStateFlow()

    private val _pushToTalkMode = MutableStateFlow(false)
    val pushToTalkMode: StateFlow<Boolean> = _pushToTalkMode.asStateFlow()

    private val _pttPressed = MutableStateFlow(false)
    val pttPressed: StateFlow<Boolean> = _pttPressed.asStateFlow()

    private val _thoughtsLog = MutableStateFlow<List<String>>(emptyList())
    val thoughtsLog: StateFlow<List<String>> = _thoughtsLog.asStateFlow()

    fun setState(newState: AzaiState, subtitle: String? = null) {
        _state.value = newState
        if (subtitle != null) _statusSubtitle.value = subtitle
    }

    fun setAudioLevel(level: Float) {
        _audioLevel.value = level.coerceIn(0f, 1f)
    }

    fun setLiveConnected(connected: Boolean) {
        _isLiveConnected.value = connected
    }

    fun setScreenVisionOn(on: Boolean) {
        _isScreenVisionOn.value = on
    }

    fun setOverlayShowing(showing: Boolean) {
        _isOverlayShowing.value = showing
    }

    fun setWakeWordActive(active: Boolean) {
        _isWakeWordActive.value = active
    }

    fun setEgoistMode(enabled: Boolean) {
        _isEgoistMode.value = enabled
        _statusSubtitle.value = if (enabled) {
            "EGOIST FLOW ACTIVE — sirf execution, koi bahana nahi"
        } else {
            "Ready hoon bhai — tap kar ya 'Hey Azai' bol"
        }
    }

    fun setReelsMinutes(minutes: Int) {
        _reelsMinutesToday.value = minutes
    }

    fun setThinkDeeperMode(enabled: Boolean) {
        _thinkDeeperMode.value = enabled
        pushThought(if (enabled) "Think Deeper ON — deep multi-step reasoning active" else "Think Deeper OFF — fast live response mode")
    }

    fun setPushToTalkMode(enabled: Boolean) {
        _pushToTalkMode.value = enabled
        if (!enabled) _pttPressed.value = false
        pushThought(if (enabled) "Push-to-Talk ON (Noisy Room Shield)" else "Hands-Free Live Voice ON")
    }

    fun setPttPressed(pressed: Boolean) {
        _pttPressed.value = pressed
    }

    fun pushThought(thought: String) {
        val ts = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        val updated = (_thoughtsLog.value + "[$ts] $thought").takeLast(40)
        _thoughtsLog.value = updated
    }

    fun clearThoughts() {
        _thoughtsLog.value = emptyList()
    }

    suspend fun requestConfirmation(title: String, description: String): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        _pendingConfirmation.value = PendingConfirmation(
            id = System.currentTimeMillis().toString(),
            title = title,
            description = description,
            deferred = deferred
        )
        return try {
            deferred.await()
        } finally {
            _pendingConfirmation.value = null
        }
    }

    fun resolveConfirmation(approved: Boolean) {
        _pendingConfirmation.value?.deferred?.complete(approved)
        _pendingConfirmation.value = null
    }
}
