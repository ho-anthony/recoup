package com.recoup.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Authenticated or guest user identity for local storage and Firebase Cloud Sync.
 */
@Serializable
data class AuthUser(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null,
    val isGuest: Boolean = true,
    val idToken: String? = null,
    val refreshToken: String? = null,
)

/**
 * Lifecycle state of user authentication.
 */
@Serializable
sealed interface AuthState {
    @Serializable
    @SerialName("loading")
    data object Loading : AuthState

    @Serializable
    @SerialName("unauthenticated")
    data object Unauthenticated : AuthState

    @Serializable
    @SerialName("guest")
    data class Guest(val user: AuthUser) : AuthState

    @Serializable
    @SerialName("authenticated")
    data class Authenticated(val user: AuthUser) : AuthState

    @Serializable
    @SerialName("error")
    data class Error(val message: String) : AuthState

    val currentUser: AuthUser?
        get() = when (this) {
            is Guest -> user
            is Authenticated -> user
            Loading, Unauthenticated, is Error -> null
        }
}
