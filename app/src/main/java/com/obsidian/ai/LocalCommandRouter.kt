package com.obsidian.ai

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Conservative offline command interpreter.
 * Only explicitly recognized, reversible navigation commands are handled.
 */
object LocalCommandRouter {
    data class Result(val message: String, val completed: Boolean)

    fun execute(context: Context, command: String): Result {
        val text = command.trim().lowercase()
        if (text.isBlank()) return Result("Please enter a command.", false)

        val settingsAction = when {
            text in listOf("settings", "open settings", "افتح الإعدادات", "الإعدادات") ->
                Settings.ACTION_SETTINGS
            text.contains("wifi") || text.contains("واي فاي") ->
                Settings.ACTION_WIFI_SETTINGS
            text.contains("bluetooth") || text.contains("بلوتوث") ->
                Settings.ACTION_BLUETOOTH_SETTINGS
            else -> null
        }

        if (settingsAction != null) {
            return try {
                context.startActivity(Intent(settingsAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Result("Opening the requested settings page.", true)
            } catch (_: Exception) {
                Result("This settings page is unavailable on this device.", false)
            }
        }

        return Result(
            "This request needs the full assistant engine. The current offline starter only supports opening Android Settings, Wi-Fi, and Bluetooth settings.",
            false
        )
    }
}
