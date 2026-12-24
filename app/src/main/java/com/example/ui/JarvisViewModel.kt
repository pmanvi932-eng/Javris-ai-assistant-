package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ConversationTurn
import com.example.ai.JarvisAiService
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisHistoryRepository
import com.example.voice.SpeechOutputManager
import com.example.voice.VoiceInputManager
import com.example.voice.VoiceLocaleOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "JarvisViewModel"
private const val PREFS_NAME = "jarvis_preferences"
private const val KEY_AUTO_SPEAK = "auto_speak"
private const val KEY_SPEECH_RATE = "speech_rate"
private const val KEY_VOICE_LOCALE = "voice_locale"

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val repository = JarvisHistoryRepository(
        JarvisDatabase.getInstance(application).jarvisDao()
    )
    private val aiService = JarvisAiService()

    private val speechOutput = SpeechOutputManager(application)
    private val voiceInput = VoiceInputManager(
        context = application,
        onFinalTranscript = { transcript ->
            if (transcript.isNotBlank()) {
                sendMessage(transcript, fromVoice = true)
            }
        },
        onErrorMessage = { error ->
            _uiState.update { it.copy(noticeMessage = error) }
        }
    )

    private val _uiState = MutableStateFlow(
        JarvisUiState(
            autoSpeak = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.0f),
            voiceLocale = VoiceLocaleOption.entries.firstOrNull {
                it.tag == prefs.getString(KEY_VOICE_LOCALE, VoiceLocaleOption.AUTO_IN.tag)
            } ?: VoiceLocaleOption.AUTO_IN
        )
    )
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null
    private var generationJob: Job? = null

    init {
        speechOutput.setSpeechRate(_uiState.value.speechRate)

        viewModelScope.launch {
            repository.sessions.collectLatest { sessions ->
                _uiState.update { it.copy(sessions = sessions) }
            }
        }

        viewModelScope.launch {
            voiceInput.isListening.collect { listening ->
                _uiState.update { it.copy(isListening = listening) }
            }
        }
        viewModelScope.launch {
            voiceInput.partialText.collect { partial ->
                _uiState.update { it.copy(partialTranscript = partial) }
            }
        }
        viewModelScope.launch {
            voiceInput.rmsLevel.collect { rms ->
                _uiState.update { it.copy(speechRmsLevel = rms) }
            }
        }
        viewModelScope.launch {
            speechOutput.isSpeaking.collect { speaking ->
                _uiState.update { it.copy(isSpeaking = speaking) }
            }
        }
        viewModelScope.launch {
            speechOutput.speakingMessageId.collect { id ->
                _uiState.update { it.copy(speakingMessageId = id) }
            }
        }
    }

    private fun observeSession(sessionId: Long) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            repository.observeMessages(sessionId).collectLatest { msgs ->
                _uiState.update { it.copy(messages = msgs) }
            }
        }
    }

    fun updateInputText(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun startNewSession() {
        stopGeneration()
        voiceInput.stopListening()
        speechOutput.stop()
        messagesJob?.cancel()
        _uiState.update {
            it.copy(
                activeSessionId = null,
                messages = emptyList(),
                inputText = "",
                generationState = GenerationState.Idle,
                lastFailedPrompt = null,
                isHistorySheetOpen = false
            )
        }
    }

    fun selectSession(sessionId: Long) {
        stopGeneration()
        voiceInput.stopListening()
        speechOutput.stop()
        _uiState.update {
            it.copy(
                activeSessionId = sessionId,
                generationState = GenerationState.Idle,
                lastFailedPrompt = null,
                isHistorySheetOpen = false
            )
        }
        observeSession(sessionId)
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            val wasActive = _uiState.value.activeSessionId == sessionId
            repository.deleteSession(sessionId)
            if (wasActive) {
                startNewSession()
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllSessions()
            startNewSession()
        }
    }

    fun sendMessage(
        rawText: String = _uiState.value.inputText,
        fromVoice: Boolean = false
    ) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        generationJob?.cancel()
        voiceInput.stopListening()
        speechOutput.stop()

        _uiState.update {
            it.copy(
                inputText = if (fromVoice) it.inputText else "",
                generationState = GenerationState.Loading,
                lastFailedPrompt = null
            )
        }

        generationJob = viewModelScope.launch {
            var sessionId = _uiState.value.activeSessionId
            try {
                if (sessionId == null) {
                    sessionId = repository.createSession(text)
                    _uiState.update { it.copy(activeSessionId = sessionId) }
                    observeSession(sessionId)
                }

                val priorMessages = repository.getMessagesOnce(sessionId)
                val historyTurns = priorMessages
                    .filter { !it.isError }
                    .map { ConversationTurn(role = it.role, text = it.content) }

                repository.addMessage(
                    sessionId = sessionId,
                    role = "user",
                    content = text
                )

                val fullReply = aiService.streamReply(
                    history = historyTurns,
                    userMessage = text,
                    onPartialText = { partial ->
                        _uiState.update {
                            it.copy(generationState = GenerationState.Streaming(partial))
                        }
                    }
                )

                if (fullReply.isNotBlank()) {
                    val savedId = repository.addMessage(
                        sessionId = sessionId,
                        role = "model",
                        content = fullReply.trim()
                    )
                    _uiState.update {
                        it.copy(generationState = GenerationState.Idle, lastFailedPrompt = null)
                    }
                    if (_uiState.value.autoSpeak || fromVoice || _uiState.value.isVoiceModeOpen) {
                        speechOutput.speak(fullReply.trim(), savedId)
                    }
                } else {
                    val emptyMsg = "Jawab nahi mila. Kripya apna sawal dobara bhejein."
                    _uiState.update {
                        it.copy(
                            generationState = GenerationState.Error(emptyMsg),
                            lastFailedPrompt = text
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Jarvis generation timed out", e)
                val msg = "Jawab aane mein samay lag raha hai. Kripya dobara koshish karein."
                _uiState.update {
                    it.copy(
                        generationState = GenerationState.Error(msg),
                        lastFailedPrompt = text
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Jarvis AI request failed", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Abhi jawab dene mein dikkat aa rahi hai. Kripya thodi der mein try karein."
                _uiState.update {
                    it.copy(
                        generationState = GenerationState.Error(msg),
                        lastFailedPrompt = text
                    )
                }
            }
        }
    }

    fun retryLastPrompt() {
        val prompt = _uiState.value.lastFailedPrompt ?: return
        sendMessage(prompt, fromVoice = false)
    }

    fun stopGeneration() {
        val current = _uiState.value.generationState
        generationJob?.cancel()
        generationJob = null
        if (current is GenerationState.Streaming && current.partialText.isNotBlank()) {
            val sessionId = _uiState.value.activeSessionId
            if (sessionId != null) {
                val partial = current.partialText.trim()
                viewModelScope.launch {
                    repository.addMessage(sessionId = sessionId, role = "model", content = partial)
                }
            }
        }
        _uiState.update { it.copy(generationState = GenerationState.Idle) }
    }

    fun startVoiceListening() {
        speechOutput.stop()
        if (_uiState.value.isGenerating) {
            stopGeneration()
        }
        voiceInput.startListening(_uiState.value.voiceLocale)
    }

    fun stopVoiceListening() {
        voiceInput.stopListening()
    }

    fun onOrbTapped() {
        when {
            _uiState.value.isListening -> voiceInput.stopListening()
            _uiState.value.isSpeaking -> speechOutput.stop()
            _uiState.value.isGenerating -> stopGeneration()
            else -> startVoiceListening()
        }
    }

    fun toggleSpeakMessage(messageId: Long, text: String) {
        if (_uiState.value.isSpeaking && _uiState.value.speakingMessageId == messageId) {
            speechOutput.stop()
        } else {
            speechOutput.speak(text, messageId)
        }
    }

    fun stopSpeaking() {
        speechOutput.stop()
    }

    fun toggleAutoSpeak() {
        val newValue = !_uiState.value.autoSpeak
        prefs.edit().putBoolean(KEY_AUTO_SPEAK, newValue).apply()
        if (!newValue) {
            speechOutput.stop()
        }
        _uiState.update { it.copy(autoSpeak = newValue) }
    }

    fun setVoiceLocale(option: VoiceLocaleOption) {
        prefs.edit().putString(KEY_VOICE_LOCALE, option.tag).apply()
        _uiState.update { it.copy(voiceLocale = option) }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.75f, 1.35f)
        prefs.edit().putFloat(KEY_SPEECH_RATE, clamped).apply()
        speechOutput.setSpeechRate(clamped)
        _uiState.update { it.copy(speechRate = clamped) }
    }

    fun setVoiceModeOpen(open: Boolean) {
        _uiState.update { it.copy(isVoiceModeOpen = open) }
        if (!open && _uiState.value.isListening) {
            voiceInput.stopListening()
        }
    }

    fun setHistorySheetOpen(open: Boolean) {
        _uiState.update { it.copy(isHistorySheetOpen = open) }
    }

    fun setSettingsSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isSettingsSheetOpen = open) }
    }

    fun showNotice(message: String) {
        _uiState.update { it.copy(noticeMessage = message) }
    }

    fun clearNotice() {
        _uiState.update { it.copy(noticeMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        generationJob?.cancel()
        messagesJob?.cancel()
        voiceInput.release()
        speechOutput.release()
    }
}
