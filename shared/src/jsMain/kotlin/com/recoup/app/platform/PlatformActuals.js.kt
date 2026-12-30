package com.recoup.app.platform

import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.datetime.LocalDate
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag
import kotlin.js.Date

private class BrowserLocalStore : PlatformLocalStore {
    private val prefix = "recoup."
    private val fallback = InMemoryLocalStore()

    private fun storageOrNull() = runCatching { window.localStorage }.getOrNull()

    override fun getString(key: String): String? {
        val storage = storageOrNull() ?: return fallback.getString(key)
        return runCatching { storage.getItem(prefix + key) }.getOrNull()
    }

    override fun putString(key: String, value: String) {
        val storage = storageOrNull()
        if (storage == null) {
            fallback.putString(key, value)
            return
        }
        runCatching { storage.setItem(prefix + key, value) }
            .onFailure { fallback.putString(key, value) }
    }

    override fun remove(key: String) {
        val storage = storageOrNull()
        if (storage == null) {
            fallback.remove(key)
            return
        }
        runCatching { storage.removeItem(prefix + key) }
    }

    override fun clear() {
        keys().forEach { remove(it) }
        fallback.clear()
    }

    override fun keys(): Set<String> {
        val storage = storageOrNull() ?: return fallback.keys()
        val result = mutableSetOf<String>()
        runCatching {
            val len = storage.length
            for (i in 0 until len) {
                val rawKey = storage.key(i)
                if (rawKey != null && rawKey.startsWith(prefix)) {
                    result.add(rawKey.removePrefix(prefix))
                }
            }
        }
        return result
    }
}

private class BrowserUrlOpener : PlatformUrlOpener {
    override fun openUrl(url: String): Boolean =
        runCatching {
            window.open(url, "_blank", "noopener,noreferrer")
            true
        }.getOrDefault(false)
}

private class BrowserFileExporter : PlatformFileExporter {
    override fun exportFile(
        fileName: String,
        mimeType: String,
        content: String,
    ): Boolean = runCatching {
        val blob = Blob(arrayOf(content), BlobPropertyBag(type = mimeType))
        val objectUrl = URL.createObjectURL(blob)
        val anchor = document.createElement("a") as HTMLAnchorElement
        anchor.href = objectUrl
        anchor.download = fileName
        anchor.style.display = "none"
        document.body?.appendChild(anchor)
        anchor.click()
        document.body?.removeChild(anchor)
        URL.revokeObjectURL(objectUrl)
        true
    }.getOrDefault(false)
}

actual fun createPlatformLocalStore(): PlatformLocalStore = BrowserLocalStore()

actual fun createPlatformUrlOpener(): PlatformUrlOpener = BrowserUrlOpener()

actual fun createPlatformFileExporter(): PlatformFileExporter = BrowserFileExporter()

actual fun currentLocalDate(): LocalDate {
    val now = Date()
    return LocalDate(
        year = now.getFullYear(),
        monthNumber = now.getMonth() + 1,
        dayOfMonth = now.getDate(),
    )
}

actual fun currentTimeMillis(): Long = Date.now().toLong()

actual suspend fun requestGoogleIdToken(): Result<String> = try {
    val promise = js("window.__recoupGoogleSignIn ? window.__recoupGoogleSignIn() : Promise.reject(new Error('Google Sign-In is still loading. Please try again.'))")
        .unsafeCast<kotlin.js.Promise<String>>()
    val token = promise.await()
    if (token.isBlank()) {
        Result.failure(Exception("Google Sign-In did not return an ID token."))
    } else {
        Result.success(token)
    }
} catch (t: Throwable) {
    val msg = t.message.orEmpty()
    val friendly = when {
        "popup-closed-by-user" in msg -> "Google Sign-In popup was closed."
        "popup-blocked" in msg -> "Popup was blocked by your browser. Please allow popups for this site."
        "unauthorized-domain" in msg -> "This domain is not yet authorized for Google Sign-In. Wait ~60s and reload."
        msg.isNotBlank() -> msg
        else -> "Google Sign-In failed. Please try again."
    }
    Result.failure(Exception(friendly, t))
}
