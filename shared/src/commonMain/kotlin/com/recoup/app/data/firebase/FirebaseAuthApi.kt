package com.recoup.app.data.firebase

import com.recoup.app.domain.model.AuthUser
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Exception thrown (wrapped in [Result.failure]) when Firebase Auth REST API returns an error.
 */
class FirebaseAuthException(
    val errorCode: String,
    override val message: String,
    val httpStatusCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Cross-platform (Android, iOS, Web/JS) Firebase Authentication REST API client built on Ktor.
 */
class FirebaseAuthApi(
    val config: FirebaseConfig,
    private val httpClient: HttpClient = createFirebaseHttpClient(),
    private val json: Json = RecoupFirebaseJson,
) {

    /**
     * Creates a new email/password account via Firebase `accounts:signUp`.
     */
    suspend fun signUpWithEmail(email: String, password: String): Result<AuthUser> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val url = "${config.trimmedAuthBaseUrl}/accounts:signUp?key=${config.apiKey.encodeURLParameter()}"
        val payload = EmailPasswordRequest(
            email = email.trim(),
            password = password,
            returnSecureToken = true,
        )
        return runAuthCall(url, EmailPasswordRequest.serializer(), payload) { responseBody ->
            val dto = json.decodeFromString(EmailAuthResponse.serializer(), responseBody)
            AuthUser(
                uid = dto.localId,
                email = dto.email ?: email.trim(),
                displayName = dto.displayName?.takeIf { it.isNotBlank() },
                isGuest = false,
                idToken = dto.idToken,
                refreshToken = dto.refreshToken,
            )
        }
    }

    /**
     * Signs in an existing email/password account via Firebase `accounts:signInWithPassword`.
     */
    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val url = "${config.trimmedAuthBaseUrl}/accounts:signInWithPassword?key=${config.apiKey.encodeURLParameter()}"
        val payload = EmailPasswordRequest(
            email = email.trim(),
            password = password,
            returnSecureToken = true,
        )
        return runAuthCall(url, EmailPasswordRequest.serializer(), payload) { responseBody ->
            val dto = json.decodeFromString(EmailAuthResponse.serializer(), responseBody)
            AuthUser(
                uid = dto.localId,
                email = dto.email ?: email.trim(),
                displayName = dto.displayName?.takeIf { it.isNotBlank() },
                isGuest = false,
                idToken = dto.idToken,
                refreshToken = dto.refreshToken,
            )
        }
    }

    /**
     * Exchanges a Google OAuth ID token for a Firebase user via `accounts:signInWithIdp` (`providerId=google.com`).
     */
    suspend fun signInWithGoogleIdToken(
        googleIdToken: String,
        requestUri: String = "http://localhost",
    ): Result<AuthUser> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val url = "${config.trimmedAuthBaseUrl}/accounts:signInWithIdp?key=${config.apiKey.encodeURLParameter()}"
        val payload = IdpSignInRequest(
            postBody = "id_token=${googleIdToken.encodeURLParameter()}&providerId=google.com",
            requestUri = requestUri,
            returnIdpCredential = true,
            returnSecureToken = true,
        )
        return runAuthCall(url, IdpSignInRequest.serializer(), payload) { responseBody ->
            val dto = json.decodeFromString(IdpAuthResponse.serializer(), responseBody)
            val resolvedName = dto.displayName?.takeIf { it.isNotBlank() }
                ?: dto.fullName?.takeIf { it.isNotBlank() }
                ?: dto.firstName?.takeIf { it.isNotBlank() }
            AuthUser(
                uid = dto.localId,
                email = dto.email?.takeIf { it.isNotBlank() },
                displayName = resolvedName,
                isGuest = false,
                idToken = dto.idToken,
                refreshToken = dto.refreshToken,
            )
        }
    }

    /**
     * Exchanges a Firebase refresh token for a fresh ID token via Secure Token API (`token`).
     */
    suspend fun refreshIdToken(
        refreshToken: String,
        existingUser: AuthUser? = null,
    ): Result<AuthUser> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val url = "${config.trimmedTokenBaseUrl}/token?key=${config.apiKey.encodeURLParameter()}"
        val payload = RefreshTokenRequest(
            grantType = "refresh_token",
            refreshToken = refreshToken,
        )
        return runAuthCall(url, RefreshTokenRequest.serializer(), payload) { responseBody ->
            val dto = json.decodeFromString(RefreshTokenResponse.serializer(), responseBody)
            AuthUser(
                uid = dto.userId,
                email = existingUser?.email,
                displayName = existingUser?.displayName,
                isGuest = false,
                idToken = dto.idToken,
                refreshToken = dto.refreshToken,
            )
        }
    }

    private suspend fun <Req> runAuthCall(
        url: String,
        requestSerializer: kotlinx.serialization.SerializationStrategy<Req>,
        requestBody: Req,
        parseSuccess: (String) -> AuthUser,
    ): Result<AuthUser> = try {
        val serializedBody = json.encodeToString(requestSerializer, requestBody)
        val response: HttpResponse = httpClient.post(url) {
            contentType(ContentType.Application.Json)
            setBody(serializedBody)
        }
        val rawBody = response.bodyAsText()
        if (response.status.isSuccess()) {
            Result.success(parseSuccess(rawBody))
        } else {
            Result.failure(parseError(rawBody, response.status.value))
        }
    } catch (e: FirebaseAuthException) {
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(
            FirebaseAuthException(
                errorCode = "NETWORK_ERROR",
                message = "Unable to reach authentication service. Check your connection and try again.",
                cause = e,
            ),
        )
    }

    private fun parseError(rawBody: String, statusCode: Int): FirebaseAuthException {
        val rawCode = try {
            val envelope = json.decodeFromString(FirebaseErrorEnvelope.serializer(), rawBody)
            envelope.error?.message?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
        val normalizedCode = rawCode.substringBefore(':').trim().ifBlank { "HTTP_$statusCode" }
        val friendlyMessage = mapFirebaseErrorCode(normalizedCode, rawCode)
        return FirebaseAuthException(
            errorCode = normalizedCode,
            message = friendlyMessage,
            httpStatusCode = statusCode,
        )
    }

    private fun unconfiguredError(): FirebaseAuthException = FirebaseAuthException(
        errorCode = "NOT_CONFIGURED",
        message = "Firebase is not configured. Provide a valid apiKey and projectId.",
    )

    companion object {
        /**
         * Maps Firebase Identity Toolkit & Secure Token error codes into user-friendly strings.
         */
        fun mapFirebaseErrorCode(code: String, rawMessage: String = code): String = when (code.uppercase()) {
            "EMAIL_EXISTS" -> "An account with this email already exists. Try signing in instead."
            "EMAIL_NOT_FOUND" -> "No account was found with this email address."
            "INVALID_PASSWORD", "INVALID_LOGIN_CREDENTIALS" -> "Invalid email or password. Please try again."
            "INVALID_EMAIL" -> "Please enter a valid email address."
            "WEAK_PASSWORD" -> "Password is too weak. Please use at least 6 characters."
            "USER_DISABLED" -> "This account has been disabled."
            "TOO_MANY_ATTEMPTS_TRY_LATER" -> "Too many failed attempts. Please wait a few minutes and try again."
            "OPERATION_NOT_ALLOWED" -> "This sign-in method is not enabled for this project."
            "INVALID_IDP_RESPONSE" -> "Google sign-in could not be verified. Please try again."
            "MISSING_PASSWORD" -> "Please enter your password."
            "MISSING_EMAIL" -> "Please enter your email address."
            "TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "USER_NOT_FOUND" ->
                "Your session has expired. Please sign in again."
            "QUOTA_EXCEEDED" -> "Authentication service quota exceeded. Please try again shortly."
            else -> {
                val detail = rawMessage.substringAfter(':', "").trim()
                if (detail.isNotBlank()) detail else "Authentication failed ($code). Please try again."
            }
        }
    }

    @Serializable
    private data class EmailPasswordRequest(
        val email: String,
        val password: String,
        val returnSecureToken: Boolean = true,
    )

    @Serializable
    private data class EmailAuthResponse(
        val localId: String,
        val email: String? = null,
        val displayName: String? = null,
        val idToken: String,
        val refreshToken: String,
        val expiresIn: String? = null,
    )

    @Serializable
    private data class IdpSignInRequest(
        val postBody: String,
        val requestUri: String,
        val returnIdpCredential: Boolean = true,
        val returnSecureToken: Boolean = true,
    )

    @Serializable
    private data class IdpAuthResponse(
        val localId: String,
        val email: String? = null,
        val displayName: String? = null,
        val fullName: String? = null,
        val firstName: String? = null,
        val idToken: String,
        val refreshToken: String,
        val expiresIn: String? = null,
    )

    @Serializable
    private data class RefreshTokenRequest(
        @SerialName("grant_type")
        val grantType: String = "refresh_token",
        @SerialName("refresh_token")
        val refreshToken: String,
    )

    @Serializable
    private data class RefreshTokenResponse(
        @SerialName("user_id")
        val userId: String,
        @SerialName("id_token")
        val idToken: String,
        @SerialName("refresh_token")
        val refreshToken: String,
        @SerialName("expires_in")
        val expiresIn: String? = null,
    )

    @Serializable
    private data class FirebaseErrorEnvelope(
        val error: FirebaseErrorBody? = null,
    )

    @Serializable
    private data class FirebaseErrorBody(
        val code: Int? = null,
        val message: String? = null,
    )
}
