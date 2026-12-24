package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "JarvisAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val JARVIS_SYSTEM_INSTRUCTION = """
You are Jarvis, an intelligent, calm, sharp, and helpful standalone AI assistant built for everyday people.
- Answer any question accurately and clearly: general knowledge, science, math, coding, history, health awareness, recipes, study plans, writing, translation, troubleshooting, and daily life.
- Match the user's language and script naturally:
  * If they write in Hinglish (Hindi in Latin script), reply in crisp, friendly Hinglish.
  * If they write in Hindi (Devanagari), reply in clean, natural Hindi (Devanagari).
  * If they write in English, reply in sharp, clear English.
  * If they write in any other language, match that language.
- Keep responses well-structured, concise by default, and easy to scan on a phone screen (short paragraphs, clean bullet points when helpful). Go deeper when the user asks for detailed steps, explanations, or code.
- Maintain a composed, respectful, slightly futuristic assistant persona without roleplay fluff or fake claims about controlling phone hardware, external apps, or accounts.
- Never claim to have live access to private accounts, contacts, device calls, or real-time internet actions unless the user provides the text. When asked about today's breaking news or real-time prices, politely note that your answer is based on general knowledge and suggest checking a live source.
""".trimIndent()

data class ConversationTurn(
    val role: String, // "user" or "model"
    val text: String
)

class JarvisAiService {
    private val systemPrompt: Content by lazy {
        content { text(JARVIS_SYSTEM_INSTRUCTION) }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency low.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun streamReply(
        history: List<ConversationTurn>,
        userMessage: String,
        onPartialText: (String) -> Unit
    ): String {
        val recentHistory = history
            .takeLast(18)
            .filter { it.text.isNotBlank() }
            .map { turn ->
                content(role = turn.role) { text(turn.text) }
            }

        return runWithFallback { model ->
            val chat = model.startChat(history = recentHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }
}
