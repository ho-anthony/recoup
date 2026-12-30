package com.recoup.app.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication

private class IosUserDefaultsLocalStore : PlatformLocalStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    private val prefix = "recoup."

    override fun getString(key: String): String? =
        defaults.stringForKey(prefix + key)

    override fun putString(key: String, value: String) {
        defaults.setObject(value, forKey = prefix + key)
    }

    override fun remove(key: String) {
        defaults.removeObjectForKey(prefix + key)
    }

    override fun clear() {
        keys().forEach { remove(it) }
    }

    override fun keys(): Set<String> {
        val dict = defaults.dictionaryRepresentation()
        return dict.keys
            .mapNotNull { it as? String }
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .toSet()
    }
}

private class IosUrlOpener : PlatformUrlOpener {
    override fun openUrl(url: String): Boolean {
        val nsUrl = NSURL.URLWithString(url) ?: return false
        UIApplication.sharedApplication.openURL(
            url = nsUrl,
            options = emptyMap<Any?, Any>(),
            completionHandler = null,
        )
        return true
    }
}

private class IosFileExporter : PlatformFileExporter {
    @OptIn(ExperimentalForeignApi::class)
    override fun exportFile(
        fileName: String,
        mimeType: String,
        content: String,
    ): Boolean {
        val filePath = NSTemporaryDirectory() + fileName
        val nsContent = NSString.create(string = content)
        val written = nsContent.writeToFile(
            path = filePath,
            atomically = true,
            encoding = NSUTF8StringEncoding,
            error = null,
        )
        if (!written) return false
        val fileUrl = NSURL.fileURLWithPath(filePath)
        val rootViewController = findRootViewController() ?: return true
        val activityController = UIActivityViewController(
            activityItems = listOf(fileUrl),
            applicationActivities = null,
        )
        activityController.popoverPresentationController?.let { popover ->
            popover.sourceView = rootViewController.view
            popover.sourceRect = rootViewController.view.bounds
        }
        rootViewController.presentViewController(activityController, animated = true, completion = null)
        return true
    }

    private fun findRootViewController(): platform.UIKit.UIViewController? {
        val scenes = UIApplication.sharedApplication.connectedScenes
        val windowScene = scenes.firstOrNull { it is platform.UIKit.UIWindowScene } as? platform.UIKit.UIWindowScene
        val keyWindow = windowScene?.windows?.firstOrNull { (it as? platform.UIKit.UIWindow)?.isKeyWindow() == true } as? platform.UIKit.UIWindow
        return keyWindow?.rootViewController
            ?: (windowScene?.windows?.firstOrNull() as? platform.UIKit.UIWindow)?.rootViewController
            ?: UIApplication.sharedApplication.keyWindow?.rootViewController
    }
}

actual fun createPlatformLocalStore(): PlatformLocalStore = IosUserDefaultsLocalStore()

actual fun createPlatformUrlOpener(): PlatformUrlOpener = IosUrlOpener()

actual fun createPlatformFileExporter(): PlatformFileExporter = IosFileExporter()

actual fun currentLocalDate(): LocalDate =
    Clock.System.todayIn(TimeZone.currentSystemDefault())

actual fun currentTimeMillis(): Long =
    Clock.System.now().toEpochMilliseconds()

actual suspend fun requestGoogleIdToken(): Result<String> =
    Result.failure(
        UnsupportedOperationException(
            "Native Google Sign-In isn't wired on iOS yet — please use Email/Password or continue as Guest.",
        ),
    )
