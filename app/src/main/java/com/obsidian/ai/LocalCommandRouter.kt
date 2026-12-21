package com.obsidian.ai

/**
 * Minimal local intent classification scaffold.
 * This does not execute actions; execution requires a reviewed, permission-aware tool layer.
 */
object LocalCommandRouter {
    enum class Intent { OPEN_APP, READ_SCREEN, UNKNOWN }

    fun classify(command: String): Intent {
        val text = command.trim().lowercase()
        return when {
            text.startsWith("open ") || text.startsWith("launch ") -> Intent.OPEN_APP
            text.contains("what is on my screen") || text.contains("read the screen") -> Intent.READ_SCREEN
            else -> Intent.UNKNOWN
        }
    }
}
