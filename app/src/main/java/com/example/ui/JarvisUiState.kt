package com.example.ui

import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.voice.VoiceLocaleOption

enum class JarvisCoreState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

sealed interface GenerationState {
    data object Idle : GenerationState
    data object Loading : GenerationState
    data class Streaming(val partialText: String) : GenerationState
    data class Error(val message: String) : GenerationState
}

data class StarterPrompt(
    val id: String,
    val category: String,
    val label: String,
    val query: String
)

val DefaultStarterPrompts = listOf(
    StarterPrompt(
        id = "space",
        category = "SCIENCE",
        label = "Black hole kya hota hai?",
        query = "Black hole kya hota hai? Aasaan Hinglish mein samjhao."
    ),
    StarterPrompt(
        id = "study",
        category = "PLANNING",
        label = "Aaj ka smart study plan banao",
        query = "Mujhe aaj 4 ghante padhai karne ke liye ek smart aur practical study plan bana do."
    ),
    StarterPrompt(
        id = "gk",
        category = "KNOWLEDGE",
        label = "भारत के 5 रोचक तथ्य",
        query = "भारत के 5 रोचक और अनसुने तथ्य हिंदी में बताइए।"
    ),
    StarterPrompt(
        id = "code",
        category = "CODING",
        label = "Python calculator code",
        query = "Write a clean, beginner-friendly Python calculator program with an example."
    ),
    StarterPrompt(
        id = "health",
        category = "DAILY LIFE",
        label = "Sardi-zukam ke gharelu upay",
        query = "Sardi-zukam aur gale ki kharash mein aaram ke liye surakshit gharelu upay batao."
    ),
    StarterPrompt(
        id = "translate",
        category = "LANGUAGE",
        label = "English polite email likho",
        query = "Ek chhota aur polite English email likho office se 1 din ki chhutti (leave) maangne ke liye."
    )
)

data class JarvisUiState(
    val activeSessionId: Long? = null,
    val sessions: List<ChatSessionEntity> = emptyList(),
    val messages: List<ChatMessageEntity> = emptyList(),
    val inputText: String = "",
    val generationState: GenerationState = GenerationState.Idle,
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val speechRmsLevel: Float = 0f,
    val isSpeaking: Boolean = false,
    val speakingMessageId: Long? = null,
    val autoSpeak: Boolean = true,
    val speechRate: Float = 1.0f,
    val voiceLocale: VoiceLocaleOption = VoiceLocaleOption.AUTO_IN,
    val isVoiceModeOpen: Boolean = false,
    val isHistorySheetOpen: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val lastFailedPrompt: String? = null,
    val noticeMessage: String? = null
) {
    val isGenerating: Boolean
        get() = generationState is GenerationState.Loading || generationState is GenerationState.Streaming

    val coreState: JarvisCoreState
        get() = when {
            isListening -> JarvisCoreState.LISTENING
            isGenerating -> JarvisCoreState.THINKING
            isSpeaking -> JarvisCoreState.SPEAKING
            generationState is GenerationState.Error -> JarvisCoreState.ERROR
            else -> JarvisCoreState.IDLE
        }

    val latestAssistantMessage: ChatMessageEntity?
        get() = messages.lastOrNull { it.role == "model" && !it.isError }
}
