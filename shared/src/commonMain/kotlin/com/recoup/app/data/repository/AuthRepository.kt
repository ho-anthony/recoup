package com.recoup.app.data.repository

import com.recoup.app.data.firebase.FirebaseAuthApi
import com.recoup.app.data.firebase.FirebaseAuthException
import com.recoup.app.data.firebase.FirebaseConfig
import com.recoup.app.data.firebase.RecoupFirebaseJson
import com.recoup.app.domain.model.AuthState
import com.recoup.app.domain.model.AuthUser
import com.recoup.app.platform.PlatformLocalStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Manages authentication lifecycle across Guest/Demo mode, Email/Password sign-up/sign-in,
 * Google Sign-In, session persistence, and Guest-to-Account migration.
 *
 * When [config] is unconfigured (`!config.isConfigured`) or [firebaseAuthApi] is null,
 * [isLocalFallback] is `true` and email/password + Google flows run against a clean
 * [PlatformLocalStore]-backed local account store so users and QA can test end-to-end
 * without live Firebase API keys.
 */
class AuthRepository(
    private val localStore: PlatformLocalStore,
    private val firebaseAuthApi: FirebaseAuthApi? = null,
    private val config: FirebaseConfig = firebaseAuthApi?.config ?: FirebaseConfig.Unconfigured,
    private val onMigrateGuestData: (suspend (fromGuestUid: String, toUser: AuthUser) -> Unit)? = null,
    private val json: Json = RecoupFirebaseJson,
) {
    /** True when operating in local-account simulation mode instead of live Firebase Auth. */
    val isLocalFallback: Boolean
        get() = !config.isConfigured || firebaseAuthApi == null

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    val currentUser: AuthUser?
        get() = _authState.value.currentUser

    /**
     * Restores any persisted guest or authenticated session from [PlatformLocalStore].
     * If configured with Firebase and a refresh token is present, refreshes the ID token
     * best-effort while keeping the cached session available offline.
     */
    suspend fun restoreSession(): AuthState {
        val raw = localStore.getString(KEY_CURRENT_SESSION)
        if (raw.isNullOrBlank()) {
            _authState.value = AuthState.Unauthenticated
            return _authState.value
        }
        val storedUser = try {
            json.decodeFromString(AuthUser.serializer(), raw)
        } catch (_: Exception) {
            localStore.remove(KEY_CURRENT_SESSION)
            _authState.value = AuthState.Unauthenticated
            return _authState.value
        }

        if (storedUser.isGuest) {
            val guestState = AuthState.Guest(storedUser)
            _authState.value = guestState
            return guestState
        }

        val resolvedUser = if (!isLocalFallback && !storedUser.refreshToken.isNullOrBlank()) {
            firebaseAuthApi!!.refreshIdToken(storedUser.refreshToken, storedUser)
                .getOrDefault(storedUser)
        } else {
            storedUser
        }
        persistSession(resolvedUser)
        val authenticatedState = AuthState.Authenticated(resolvedUser)
        _authState.value = authenticatedState
        return authenticatedState
    }

    /**
     * Enters persistent Guest / Demo mode (`uid = "guest-local"`, `isGuest = true`).
     */
    fun enterGuestMode(): AuthUser {
        val guest = AuthUser(
            uid = GUEST_UID,
            email = null,
            displayName = "Guest",
            isGuest = true,
        )
        persistSession(guest)
        _authState.value = AuthState.Guest(guest)
        return guest
    }

    /**
     * Registers a new Email/Password account using Firebase Auth when configured, or the local
     * account store when [isLocalFallback] is true.
     */
    suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String? = null,
    ): Result<AuthUser> {
        val result = createEmailAccountInternal(email, password, displayName)
        result.onSuccess { user ->
            persistSession(user)
            _authState.value = AuthState.Authenticated(user)
        }
        return result
    }

    /**
     * Signs in an existing Email/Password account using Firebase Auth when configured, or the
     * local account store when [isLocalFallback] is true.
     */
    suspend fun signInWithEmail(
        email: String,
        password: String,
    ): Result<AuthUser> {
        val trimmedEmail = email.trim()
        val validationError = validateCredentials(trimmedEmail, password, requireMinLength = false)
        if (validationError != null) {
            return Result.failure(validationError)
        }

        val result = if (!isLocalFallback) {
            firebaseAuthApi!!.signInWithEmail(trimmedEmail, password)
        } else {
            signInLocalAccount(trimmedEmail, password)
        }
        result.onSuccess { user ->
            persistSession(user)
            _authState.value = AuthState.Authenticated(user)
        }
        return result
    }

    /**
     * Signs in with Google via Firebase IdP (`accounts:signInWithIdp`) when configured, or via
     * a persistent local demo Google account when [isLocalFallback] is true.
     */
    suspend fun signInWithGoogle(
        googleIdToken: String? = null,
        demoEmail: String = "demo.user@gmail.com",
        demoDisplayName: String = "Recoup Demo User",
    ): Result<AuthUser> {
        val result = signInWithGoogleInternal(googleIdToken, demoEmail, demoDisplayName)
        result.onSuccess { user ->
            persistSession(user)
            _authState.value = AuthState.Authenticated(user)
        }
        return result
    }

    /**
     * Refreshes the active user's Firebase ID token if authenticated against live Firebase.
     */
    suspend fun refreshSessionToken(): Result<AuthUser> {
        val user = currentUser
            ?: return Result.failure(FirebaseAuthException("NO_SESSION", "No active user session."))
        if (user.isGuest || isLocalFallback || user.refreshToken.isNullOrBlank()) {
            return Result.success(user)
        }
        val refreshed = firebaseAuthApi!!.refreshIdToken(user.refreshToken, user)
        refreshed.onSuccess { updated ->
            persistSession(updated)
            _authState.value = AuthState.Authenticated(updated)
        }
        return refreshed
    }

    /**
     * Upgrades the active Guest session to a permanent Email/Password account, migrating 100% of
     * the guest's [com.recoup.app.domain.model.PortfolioSnapshot] into the new account's local
     * storage and Cloud Firestore (when configured).
     */
    suspend fun upgradeGuestToAccount(
        email: String,
        password: String,
        displayName: String? = null,
        portfolioRepository: PortfolioRepository? = null,
    ): Result<AuthUser> {
        val fromGuestUid = currentUser?.takeIf { it.isGuest }?.uid ?: GUEST_UID
        val accountResult = createEmailAccountInternal(email, password, displayName)
        val newUser = accountResult.getOrElse { return Result.failure(it) }

        migratePortfolio(fromGuestUid, newUser, portfolioRepository)
        persistSession(newUser)
        _authState.value = AuthState.Authenticated(newUser)
        return Result.success(newUser)
    }

    /**
     * Upgrades the active Guest session using Google Sign-In, preserving and migrating the
     * guest's [com.recoup.app.domain.model.PortfolioSnapshot].
     */
    suspend fun upgradeGuestWithGoogle(
        googleIdToken: String? = null,
        demoEmail: String = "demo.user@gmail.com",
        demoDisplayName: String = "Recoup Demo User",
        portfolioRepository: PortfolioRepository? = null,
    ): Result<AuthUser> {
        val fromGuestUid = currentUser?.takeIf { it.isGuest }?.uid ?: GUEST_UID
        val accountResult = signInWithGoogleInternal(googleIdToken, demoEmail, demoDisplayName)
        val newUser = accountResult.getOrElse { return Result.failure(it) }

        migratePortfolio(fromGuestUid, newUser, portfolioRepository)
        persistSession(newUser)
        _authState.value = AuthState.Authenticated(newUser)
        return Result.success(newUser)
    }

    /**
     * Signs out the active user and clears the stored session token.
     */
    fun signOut() {
        localStore.remove(KEY_CURRENT_SESSION)
        _authState.value = AuthState.Unauthenticated
    }

    private suspend fun migratePortfolio(
        fromGuestUid: String,
        newUser: AuthUser,
        portfolioRepository: PortfolioRepository?,
    ) {
        if (portfolioRepository != null) {
            portfolioRepository.migrateGuestData(fromGuestUid, newUser)
        } else {
            onMigrateGuestData?.invoke(fromGuestUid, newUser)
        }
    }

    private suspend fun createEmailAccountInternal(
        email: String,
        password: String,
        displayName: String?,
    ): Result<AuthUser> {
        val trimmedEmail = email.trim()
        val validationError = validateCredentials(trimmedEmail, password, requireMinLength = true)
        if (validationError != null) {
            return Result.failure(validationError)
        }
        val cleanDisplayName = displayName?.trim()?.takeIf { it.isNotBlank() }

        return if (!isLocalFallback) {
            firebaseAuthApi!!.signUpWithEmail(trimmedEmail, password).map { user ->
                if (user.displayName == null && cleanDisplayName != null) {
                    user.copy(displayName = cleanDisplayName)
                } else {
                    user
                }
            }
        } else {
            createLocalAccount(trimmedEmail, password, cleanDisplayName)
        }
    }

    private suspend fun signInWithGoogleInternal(
        googleIdToken: String?,
        demoEmail: String,
        demoDisplayName: String,
    ): Result<AuthUser> {
        return if (!isLocalFallback) {
            val token = googleIdToken?.trim().orEmpty()
            if (token.isBlank()) {
                Result.failure(
                    FirebaseAuthException(
                        errorCode = "MISSING_ID_TOKEN",
                        message = "Google Sign-In requires a valid ID token.",
                    ),
                )
            } else {
                firebaseAuthApi!!.signInWithGoogleIdToken(token)
            }
        } else {
            val normalized = demoEmail.trim().lowercase()
            val uid = "local-google-${stableHashHex(normalized)}"
            Result.success(
                AuthUser(
                    uid = uid,
                    email = demoEmail.trim(),
                    displayName = demoDisplayName.trim().ifBlank { "Google User" },
                    isGuest = false,
                    idToken = "local-demo-token-$uid",
                    refreshToken = "local-demo-refresh-$uid",
                ),
            )
        }
    }

    private fun createLocalAccount(
        email: String,
        password: String,
        displayName: String?,
    ): Result<AuthUser> {
        val normalized = email.lowercase()
        val accounts = loadLocalAccounts().toMutableMap()
        if (normalized in accounts) {
            return Result.failure(
                FirebaseAuthException(
                    errorCode = "EMAIL_EXISTS",
                    message = FirebaseAuthApi.mapFirebaseErrorCode("EMAIL_EXISTS"),
                ),
            )
        }
        val uid = "local-${stableHashHex(normalized)}"
        val resolvedName = displayName ?: email.substringBefore('@')
        val record = LocalAccountRecord(
            uid = uid,
            email = email,
            displayName = resolvedName,
            passwordHash = hashPassword(normalized, password),
        )
        accounts[normalized] = record
        saveLocalAccounts(accounts)
        return Result.success(
            AuthUser(
                uid = uid,
                email = email,
                displayName = resolvedName,
                isGuest = false,
                idToken = "local-token-$uid",
                refreshToken = "local-refresh-$uid",
            ),
        )
    }

    private fun signInLocalAccount(email: String, password: String): Result<AuthUser> {
        val normalized = email.lowercase()
        val record = loadLocalAccounts()[normalized]
            ?: return Result.failure(
                FirebaseAuthException(
                    errorCode = "INVALID_LOGIN_CREDENTIALS",
                    message = FirebaseAuthApi.mapFirebaseErrorCode("INVALID_LOGIN_CREDENTIALS"),
                ),
            )
        val expectedHash = hashPassword(normalized, password)
        if (record.passwordHash != expectedHash) {
            return Result.failure(
                FirebaseAuthException(
                    errorCode = "INVALID_LOGIN_CREDENTIALS",
                    message = FirebaseAuthApi.mapFirebaseErrorCode("INVALID_LOGIN_CREDENTIALS"),
                ),
            )
        }
        return Result.success(
            AuthUser(
                uid = record.uid,
                email = record.email,
                displayName = record.displayName,
                isGuest = false,
                idToken = "local-token-${record.uid}",
                refreshToken = "local-refresh-${record.uid}",
            ),
        )
    }

    private fun validateCredentials(
        email: String,
        password: String,
        requireMinLength: Boolean,
    ): FirebaseAuthException? {
        if (email.isBlank()) {
            return FirebaseAuthException(
                errorCode = "MISSING_EMAIL",
                message = FirebaseAuthApi.mapFirebaseErrorCode("MISSING_EMAIL"),
            )
        }
        val atIdx = email.indexOf('@')
        val dotIdx = email.lastIndexOf('.')
        if (atIdx <= 0 || dotIdx <= atIdx + 1 || dotIdx >= email.length - 1) {
            return FirebaseAuthException(
                errorCode = "INVALID_EMAIL",
                message = FirebaseAuthApi.mapFirebaseErrorCode("INVALID_EMAIL"),
            )
        }
        if (password.isBlank()) {
            return FirebaseAuthException(
                errorCode = "MISSING_PASSWORD",
                message = FirebaseAuthApi.mapFirebaseErrorCode("MISSING_PASSWORD"),
            )
        }
        if (requireMinLength && password.length < 6) {
            return FirebaseAuthException(
                errorCode = "WEAK_PASSWORD",
                message = FirebaseAuthApi.mapFirebaseErrorCode("WEAK_PASSWORD"),
            )
        }
        return null
    }

    private fun persistSession(user: AuthUser) {
        val serialized = json.encodeToString(AuthUser.serializer(), user)
        localStore.putString(KEY_CURRENT_SESSION, serialized)
    }

    private fun loadLocalAccounts(): Map<String, LocalAccountRecord> {
        val raw = localStore.getString(KEY_LOCAL_ACCOUNTS) ?: return emptyMap()
        return try {
            json.decodeFromString(localAccountsMapSerializer, raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveLocalAccounts(accounts: Map<String, LocalAccountRecord>) {
        localStore.putString(KEY_LOCAL_ACCOUNTS, json.encodeToString(localAccountsMapSerializer, accounts))
    }

    private fun hashPassword(normalizedEmail: String, password: String): String =
        stableHashHex("recoup-v1::$normalizedEmail::$password")

    private fun stableHashHex(input: String): String {
        // Pure-Kotlin 64-bit FNV-1a hash (identical across Android, iOS, and JS).
        var hash = -0x340d631b7bdddcdbL // 0xcbf29ce484222325UL as signed Long
        val prime = 0x100000001b3L
        for (ch in input) {
            hash = hash xor ch.code.toLong()
            hash *= prime
        }
        return hash.toULong().toString(16).padStart(16, '0')
    }

    @Serializable
    private data class LocalAccountRecord(
        val uid: String,
        val email: String,
        val displayName: String,
        val passwordHash: String,
    )

    companion object {
        const val GUEST_UID: String = "guest-local"
        private const val KEY_CURRENT_SESSION: String = "recoup.auth.session"
        private const val KEY_LOCAL_ACCOUNTS: String = "recoup.auth.local_accounts"

        private val localAccountsMapSerializer =
            MapSerializer(String.serializer(), LocalAccountRecord.serializer())
    }
}
