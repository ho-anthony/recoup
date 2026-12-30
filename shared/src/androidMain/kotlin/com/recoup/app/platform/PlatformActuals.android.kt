package com.recoup.app.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import java.io.File

/**
 * Holds the Android application context initialized from MainActivity.
 * Falls back gracefully to in-memory storage during JVM unit tests.
 */
object AndroidPlatformContext {
    @Volatile
    var appContext: Context? = null
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}

private class AndroidSharedPrefsLocalStore(
    private val context: Context,
) : PlatformLocalStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    override fun keys(): Set<String> = prefs.all.keys.toSet()

    companion object {
        private const val PREFS_NAME = "recoup_local_store"
    }
}

private class AndroidUrlOpener(
    private val contextProvider: () -> Context?,
) : PlatformUrlOpener {
    override fun openUrl(url: String): Boolean {
        val context = contextProvider() ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                // Attempt launch anyway on Android 11+ where package visibility may hide browsers
                context.startActivity(intent)
                true
            }
        }.getOrDefault(false)
    }
}

private class AndroidFileExporter(
    private val contextProvider: () -> Context?,
) : PlatformFileExporter {
    override fun exportFile(
        fileName: String,
        mimeType: String,
        content: String,
    ): Boolean {
        val context = contextProvider() ?: return false
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportsDir, safeName)
            outFile.writeText(content, Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }
}

actual fun createPlatformLocalStore(): PlatformLocalStore {
    val context = AndroidPlatformContext.appContext
    return if (context != null) {
        AndroidSharedPrefsLocalStore(context)
    } else {
        InMemoryLocalStore()
    }
}

actual fun createPlatformUrlOpener(): PlatformUrlOpener =
    AndroidUrlOpener { AndroidPlatformContext.appContext }

actual fun createPlatformFileExporter(): PlatformFileExporter =
    AndroidFileExporter { AndroidPlatformContext.appContext }

actual fun currentLocalDate(): LocalDate =
    Clock.System.todayIn(TimeZone.currentSystemDefault())

actual fun currentTimeMillis(): Long =
    Clock.System.now().toEpochMilliseconds()

actual suspend fun requestGoogleIdToken(): Result<String> =
    Result.failure(
        UnsupportedOperationException(
            "Native Google Sign-In isn't wired on Android yet — please use Email/Password or continue as Guest.",
        ),
    )
