package com.obsidian.ai

/** A single turn in the conversation, using provider-neutral roles. */
data class AiMessage(
    val role: Role,
    val content: String
) {
    enum class Role { SYSTEM, USER, ASSISTANT }
}

data class AiReply(
    val text: String,
    val provider: String,
    val model: String
)

sealed interface AiEngineResult {
    data class Success(val reply: AiReply) : AiEngineResult
    data class Failure(val reason: String, val retryable: Boolean = false) : AiEngineResult
}

/**
 * Provider-neutral contract. Local and cloud engines implement the same interface,
 * allowing the hybrid router to switch providers without changing the UI.
 */
interface AiEngine {
    val id: String
    suspend fun respond(messages: List<AiMessage>): AiEngineResult
}

enum class AiMode {
    LOCAL_ONLY,
    CLOUD_ONLY,
    HYBRID
}
