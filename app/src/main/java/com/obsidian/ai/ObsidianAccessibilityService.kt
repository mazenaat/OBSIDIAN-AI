package com.obsidian.ai

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class ObsidianAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Initial scaffold: no automatic actions are performed.
        // Task execution will be added with explicit user-initiated commands.
    }

    override fun onInterrupt() = Unit
}
