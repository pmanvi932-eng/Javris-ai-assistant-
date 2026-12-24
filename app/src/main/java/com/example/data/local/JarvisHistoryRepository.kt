package com.example.data.local

import kotlinx.coroutines.flow.Flow

class JarvisHistoryRepository(private val dao: JarvisDao) {
    val sessions: Flow<List<ChatSessionEntity>> = dao.observeSessions()

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(sessionId)

    suspend fun getMessagesOnce(sessionId: Long): List<ChatMessageEntity> =
        dao.getMessagesOnce(sessionId)

    suspend fun createSession(firstQuestion: String): Long {
        val cleaned = firstQuestion.trim().replace(Regex("\\s+"), " ")
        val title = if (cleaned.length > 44) cleaned.take(44).trimEnd() + "…" else cleaned
        return dao.insertSession(ChatSessionEntity(title = title.ifBlank { "New Conversation" }))
    }

    suspend fun addMessage(
        sessionId: Long,
        role: String,
        content: String,
        isError: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = role,
                content = content,
                isError = isError,
                timestamp = now
            )
        )
        dao.touchSession(sessionId, now)
        return id
    }

    suspend fun deleteMessage(messageId: Long) {
        dao.deleteMessage(messageId)
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.deleteSession(sessionId)
    }

    suspend fun clearAllSessions() {
        dao.deleteAllSessions()
    }
}
