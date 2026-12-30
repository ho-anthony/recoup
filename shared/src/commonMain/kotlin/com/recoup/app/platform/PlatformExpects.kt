package com.recoup.app.platform

import kotlinx.datetime.LocalDate

/**
 * Key-value string persistence backed by SharedPreferences (Android),
 * NSUserDefaults (iOS), and window.localStorage (Web).
 */
interface PlatformLocalStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
    fun clear()
    fun keys(): Set<String>
}

/**
 * In-memory implementation of [PlatformLocalStore] for unit tests and headless fallbacks.
 */
class InMemoryLocalStore(
    initialData: Map<String, String> = emptyMap(),
) : PlatformLocalStore {
    private val map = initialData.toMutableMap()

    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) {
        map[key] = value
    }

    override fun remove(key: String) {
        map.remove(key)
    }

    override fun clear() {
        map.clear()
    }

    override fun keys(): Set<String> = map.keys.toSet()
}

/**
 * Opens an external URL (e.g., issuer enrollment or official terms page) in the system browser.
 */
interface PlatformUrlOpener {
    fun openUrl(url: String): Boolean
}

/**
 * Exports or shares a generated text file (such as a `.ics` calendar reminder file).
 */
interface PlatformFileExporter {
    fun exportFile(
        fileName: String,
        mimeType: String = "text/calendar;charset=utf-8",
        content: String,
    ): Boolean
}

expect fun createPlatformLocalStore(): PlatformLocalStore

expect fun createPlatformUrlOpener(): PlatformUrlOpener

expect fun createPlatformFileExporter(): PlatformFileExporter

expect fun currentLocalDate(): LocalDate

expect fun currentTimeMillis(): Long

/**
 * Triggers the platform-native Google Sign-In flow (e.g., Firebase JS popup on Web)
 * and returns a Google OAuth ID token suitable for Firebase `accounts:signInWithIdp`.
 */
expect suspend fun requestGoogleIdToken(): Result<String>
