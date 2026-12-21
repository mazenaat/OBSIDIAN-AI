package com.obsidian.ai

import android.content.Context

/**
 * Minimal user-controlled memory stored in this app's private SharedPreferences.
 * Entries stay on-device and are not uploaded by this class.
 */
object LocalMemoryStore {
    private const val PREFS_NAME = "obsidian_local_memory"
    private const val KEY_ENTRIES = "entries"
    private const val MAX_ENTRIES = 30

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun remember(context: Context, entry: String): Boolean {
        val clean = entry.trim().take(500)
        if (clean.isBlank()) return false
        val entries = preferences(context).getStringSet(KEY_ENTRIES, emptySet())
            .orEmpty().toMutableSet()
        entries.remove(clean)
        entries.add(clean)
        while (entries.size > MAX_ENTRIES) {
            entries.remove(entries.first())
        }
        return preferences(context).edit().putStringSet(KEY_ENTRIES, entries).commit()
    }

    fun all(context: Context): List<String> =
        preferences(context).getStringSet(KEY_ENTRIES, emptySet())
            .orEmpty().toList().sorted()

    fun clear(context: Context): Boolean =
        preferences(context).edit().remove(KEY_ENTRIES).commit()
}
