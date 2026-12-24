package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "SpeechOutputManager"
private val DEVANAGARI_REGEX = Regex("[\\u0900-\\u097F]")
private val CODE_BLOCK_REGEX = Regex("```[\\s\\S]*?```")
private val INLINE_MARKDOWN_REGEX = Regex("[*_`#~>]+")

class SpeechOutputManager(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var pendingSpeech: Pair<String, Long?>? = null
    private var currentSpeechRate: Float = 1.0f

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                tts?.setSpeechRate(currentSpeechRate)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        _speakingMessageId.value = null
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        _speakingMessageId.value = null
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        Log.w(TAG, "TTS utterance error code=$errorCode")
                        _isSpeaking.value = false
                        _speakingMessageId.value = null
                    }
                })
                pendingSpeech?.let { (text, id) ->
                    pendingSpeech = null
                    speak(text, id)
                }
            } else {
                Log.w(TAG, "TextToSpeech initialization failed with status=$status")
            }
        }
    }

    fun setSpeechRate(rate: Float) {
        currentSpeechRate = rate.coerceIn(0.7f, 1.4f)
        if (isInitialized) {
            tts?.setSpeechRate(currentSpeechRate)
        }
    }

    fun speak(rawText: String, messageId: Long? = null) {
        val cleanText = sanitizeForSpeech(rawText)
        if (cleanText.isBlank()) return

        if (!isInitialized) {
            pendingSpeech = cleanText to messageId
            return
        }

        val locale = if (DEVANAGARI_REGEX.containsMatchIn(cleanText)) {
            Locale.forLanguageTag("hi-IN")
        } else {
            Locale.forLanguageTag("en-IN")
        }
        val langResult = tts?.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            tts?.setLanguage(Locale.US)
        }

        _speakingMessageId.value = messageId
        _isSpeaking.value = true
        val utteranceId = "jarvis_${messageId ?: System.currentTimeMillis()}"
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        pendingSpeech = null
        _isSpeaking.value = false
        _speakingMessageId.value = null
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping TTS", e)
        }
    }

    fun release() {
        stop()
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error shutting down TTS", e)
        } finally {
            tts = null
            isInitialized = false
        }
    }

    private fun sanitizeForSpeech(input: String): String {
        val withoutCode = CODE_BLOCK_REGEX.replace(input, " Code block screen par dikhaya gaya hai. ")
        val withoutMarkdown = INLINE_MARKDOWN_REGEX.replace(withoutCode, " ")
        return withoutMarkdown.replace(Regex("\\s+"), " ").trim().take(3200)
    }
}
