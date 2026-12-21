package com.obsidian.ai

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Executes only explicit navigation commands submitted by the user in OBSIDIAN AI.
 * Android requires the user to enable this service manually in Accessibility settings.
 */
class ObsidianAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityCommandBridge.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Screen content is not collected or transmitted in this initial implementation.
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        AccessibilityCommandBridge.detach(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        AccessibilityCommandBridge.detach(this)
        super.onDestroy()
    }
}

/** In-process bridge; it does not persist screen content or run background commands. */
object AccessibilityCommandBridge {
    @Volatile
    private var activeService: ObsidianAccessibilityService? = null

    internal fun attach(service: ObsidianAccessibilityService) {
        activeService = service
    }

    internal fun detach(service: ObsidianAccessibilityService) {
        if (activeService === service) activeService = null
    }

    fun perform(action: Int): Boolean =
        activeService?.performGlobalAction(action) ?: false

    fun isEnabled(): Boolean = activeService != null
}
