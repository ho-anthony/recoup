package com.recoup.app.data.firebase

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Shared JSON configuration used across Firebase REST APIs and local repositories.
 */
internal val RecoupFirebaseJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
}

/**
 * Configuration for connecting Recoup to Firebase Authentication and Cloud Firestore REST v1 APIs.
 *
 * When [apiKey] or [projectId] is blank ([Unconfigured]), repositories operate in seamless
 * offline / local-fallback mode so the app and QA flows work end-to-end without live API keys.
 */
data class FirebaseConfig(
    val apiKey: String = "",
    val projectId: String = "",
    val firestoreDatabaseId: String = DEFAULT_DATABASE_ID,
    val authBaseUrl: String = DEFAULT_AUTH_BASE_URL,
    val tokenBaseUrl: String = DEFAULT_TOKEN_BASE_URL,
    val firestoreBaseUrl: String = DEFAULT_FIRESTORE_BASE_URL,
) {
    /** True when both [apiKey] and [projectId] are non-blank. */
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && projectId.isNotBlank()

    internal val trimmedAuthBaseUrl: String
        get() = authBaseUrl.trimEnd('/')

    internal val trimmedTokenBaseUrl: String
        get() = tokenBaseUrl.trimEnd('/')

    internal val firestoreDocumentsBaseUrl: String
        get() = "${firestoreBaseUrl.trimEnd('/')}/projects/$projectId/databases/$firestoreDatabaseId/documents"

    companion object {
        const val DEFAULT_DATABASE_ID: String = "(default)"
        const val DEFAULT_AUTH_BASE_URL: String = "https://identitytoolkit.googleapis.com/v1"
        const val DEFAULT_TOKEN_BASE_URL: String = "https://securetoken.googleapis.com/v1"
        const val DEFAULT_FIRESTORE_BASE_URL: String = "https://firestore.googleapis.com/v1"

        /** Default unconfigured instance for offline / local-account simulation mode. */
        val Unconfigured: FirebaseConfig = FirebaseConfig(
            apiKey = "",
            projectId = "",
        )

        /** Live Recoup Firebase project (Starter Tier: dark-sonar-p3zd3 / recoup-db). */
        val RecoupLive: FirebaseConfig = FirebaseConfig(
            apiKey = "AIzaSyBHgcEmkemZ80EwRNtjFYk65j4WelUL-yI",
            projectId = "dark-sonar-p3zd3",
            firestoreDatabaseId = "recoup-db",
        )

        /**
         * Convenience factory targeting a local Firebase Emulator Suite (matching `firebase/firebase.json`).
         */
        fun emulator(
            projectId: String = "demo-recoup",
            apiKey: String = "demo-api-key",
            host: String = "127.0.0.1",
            authPort: Int = 9099,
            firestorePort: Int = 8080,
        ): FirebaseConfig = FirebaseConfig(
            apiKey = apiKey,
            projectId = projectId,
            authBaseUrl = "http://$host:$authPort/identitytoolkit.googleapis.com/v1",
            tokenBaseUrl = "http://$host:$authPort/securetoken.googleapis.com/v1",
            firestoreBaseUrl = "http://$host:$firestorePort/v1",
        )
    }
}

/**
 * Creates a platform-appropriate Ktor [HttpClient] preconfigured with kotlinx.serialization JSON.
 */
fun createFirebaseHttpClient(json: Json = RecoupFirebaseJson): HttpClient = HttpClient {
    install(ContentNegotiation) {
        json(json)
    }
}
