package com.obsidian.ai

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Small, deterministic offline command router.
 * It only performs reversible navigation actions explicitly requested by the user.
 */
object LocalCommandRouter {
    data class Result(val message: String, val completed: Boolean)

    private data class AppTarget(
        val packages: List<String>,
        val names: List<String>
    )

    private val appTargets = listOf(
        AppTarget(listOf("com.whatsapp"), listOf("whatsapp", "واتساب", "واتس اب")),
        AppTarget(listOf("com.google.android.youtube"), listOf("youtube", "يوتيوب")),
        AppTarget(listOf("com.android.chrome"), listOf("chrome", "كروم", "متصفح كروم")),
        AppTarget(listOf("com.google.android.gm"), listOf("gmail", "جيميل", "البريد")),
        AppTarget(listOf("com.google.android.apps.maps"), listOf("maps", "google maps", "خرائط", "خرائط جوجل")),
        AppTarget(listOf("com.android.vending"), listOf("play store", "google play", "متجر بلاي", "بلاي ستور")),
        AppTarget(listOf("com.google.android.calculator"), listOf("calculator", "الحاسبة", "آلة حاسبة"))
    )

    fun execute(context: Context, command: String): Result {
        val text = command.trim().lowercase()
            .replace(Regex("\\s+"), " ")
        if (text.isBlank()) return Result("Please enter a command.", false)

        if (text.startsWith("remember that ") || text.startsWith("remember ") ||
            text.startsWith("تذكر أن ") || text.startsWith("تذكر ")
        ) {
            val entry = when {
                text.startsWith("remember that ") -> command.trim().substringAfter("remember that ", "")
                text.startsWith("remember ") -> command.trim().substringAfter("remember ", "")
                text.startsWith("تذكر أن ") -> command.trim().substringAfter("تذكر أن ", "")
                else -> command.trim().substringAfter("تذكر ", "")
            }.trim()
            return if (LocalMemoryStore.remember(context, entry)) {
                Result("Saved privately on this device.", true)
            } else {
                Result("I could not save that memory. Please try again.", false)
            }
        }

        if (text in listOf("what do you remember", "show memory", "my memory", "ماذا تتذكر", "اعرض الذاكرة", "ذاكرتي")) {
            val entries = LocalMemoryStore.all(context)
            return if (entries.isEmpty()) {
                Result("Your on-device memory is empty.", true)
            } else {
                Result("On-device memory:\\n" + entries.joinToString("\\n• ", prefix = "• "), true)
            }
        }

        if (text in listOf("forget memory", "clear memory", "امسح الذاكرة", "احذف الذاكرة")) {
            return Result("This will erase all saved memories on this device. To confirm, type: confirm forget memory", false)
        }

        if (text in listOf("confirm forget memory", "تأكيد حذف الذاكرة")) {
            return if (LocalMemoryStore.clear(context)) {
                Result("All saved memories on this device have been erased.", true)
            } else {
                Result("Memory could not be cleared. Try again.", false)
            }
        }

        val action = when (text) {
            "settings", "open settings", "افتح الإعدادات", "الإعدادات" ->
                Settings.ACTION_SETTINGS
            "wifi", "wi-fi", "open wifi", "open wi-fi", "افتح الواي فاي", "افتح إعدادات الواي فاي" ->
                Settings.ACTION_WIFI_SETTINGS
            "bluetooth", "open bluetooth", "افتح البلوتوث", "افتح إعدادات البلوتوث" ->
                Settings.ACTION_BLUETOOTH_SETTINGS
            "sound settings", "open sound settings", "إعدادات الصوت", "افتح إعدادات الصوت" ->
                Settings.ACTION_SOUND_SETTINGS
            "accessibility settings", "open accessibility settings", "إعدادات إمكانية الوصول", "افتح إمكانية الوصول" ->
                Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> null
        }

        if (action != null) {
            return try {
                context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Result("Opening the requested settings page.", true)
            } catch (_: Exception) {
                Result("This settings page is unavailable on this device.", false)
            }
        }

        val globalAction = when (text) {
            "back", "go back", "رجوع", "ارجع" ->
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
            "home", "go home", "الشاشة الرئيسية", "افتح الرئيسية" ->
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
            "notifications", "open notifications", "الإشعارات", "افتح الإشعارات" ->
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
            "quick settings", "open quick settings", "الإعدادات السريعة" ->
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
            else -> null
        }

        if (globalAction != null) {
            if (!AccessibilityCommandBridge.isEnabled()) {
                return Result(
                    "Enable OBSIDIAN AI in Android Settings > Accessibility, then try again.",
                    false
                )
            }
            return if (AccessibilityCommandBridge.perform(globalAction)) {
                Result("Navigation action completed.", true)
            } else {
                Result("Android did not allow that navigation action.", false)
            }
        }

        val requestedApp = appTargets.firstOrNull { target ->
            target.names.any { name ->
                text == name || text == "open $name" || text == "افتح $name" ||
                    text == "شغل $name" || text == "تشغيل $name"
            }
        }

        if (requestedApp != null) {
            for (packageName in requestedApp.packages) {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                if (launchIntent != null) {
                    return try {
                        context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        Result("Opening the requested app.", true)
                    } catch (_: Exception) {
                        Result("Android could not open that app.", false)
                    }
                }
            }
            return Result("That app is not installed or does not expose a launch screen.", false)
        }

        return Result(
            "I could not match that command offline. Try Settings, Wi-Fi, Bluetooth, Sound settings, Accessibility settings, Back, Home, Notifications, Quick Settings, app names, or memory commands such as “remember that…”, “show memory”, and “forget memory”.",
            false
        )
    }
}
