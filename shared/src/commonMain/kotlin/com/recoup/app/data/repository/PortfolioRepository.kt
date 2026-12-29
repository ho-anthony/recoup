package com.recoup.app.data.repository

import com.recoup.app.data.firebase.FirestoreApi
import com.recoup.app.data.firebase.RecoupFirebaseJson
import com.recoup.app.domain.model.AuthUser
import com.recoup.app.domain.model.BenefitOverride
import com.recoup.app.domain.model.BenefitTemplate
import com.recoup.app.domain.model.CardholderProfile
import com.recoup.app.domain.model.PortfolioSnapshot
import com.recoup.app.domain.model.RecoupmentSettings
import com.recoup.app.domain.model.RedemptionRecord
import com.recoup.app.domain.model.UserCard
import com.recoup.app.platform.PlatformLocalStore
import com.recoup.app.platform.currentTimeMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Offline-first repository managing the user's [PortfolioSnapshot] (cards, redemptions,
 * cardholder profiles, settings) and per-user onboarding completion state.
 *
 * Every mutation persists immediately to [PlatformLocalStore] keyed by `uid`, and pushes to
 * [FirestoreApi] whenever an authenticated non-guest user has a configured Firebase backend.
 */
class PortfolioRepository(
    private val localStore: PlatformLocalStore,
    private val firestoreApi: FirestoreApi? = null,
    private val clock: () -> Long = { currentTimeMillis() },
    private val json: Json = RecoupFirebaseJson,
) {
    private val mutex = Mutex()
    private var activeUser: AuthUser? = null

    private val _activeUid = MutableStateFlow<String?>(null)
    val activeUid: StateFlow<String?> = _activeUid.asStateFlow()

    private val _snapshot = MutableStateFlow(defaultSnapshot())
    val snapshot: StateFlow<PortfolioSnapshot> = _snapshot.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(false)
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    /**
     * Synchronously loads the locally cached portfolio for [uid] without performing cloud I/O.
     */
    fun loadLocal(uid: String): PortfolioSnapshot {
        val loaded = readLocalSnapshot(uid) ?: defaultSnapshot()
        val ensured = ensureDefaultCardholder(loaded)
        val onboarded = readLocalOnboarding(uid) ?: ensured.cards.isNotEmpty()
        activeUser = activeUser?.takeIf { it.uid == uid } ?: AuthUser(uid = uid, isGuest = uid == AuthRepository.GUEST_UID)
        _activeUid.value = uid
        _snapshot.value = ensured
        _onboardingCompleted.value = onboarded
        return ensured
    }

    /**
     * Loads the portfolio for [user] immediately from local storage, then reconciles with
     * Cloud Firestore when [user] is authenticated and Firebase is configured.
     */
    suspend fun loadForUser(user: AuthUser): Result<PortfolioSnapshot> = mutex.withLock {
        activeUser = user
        _activeUid.value = user.uid

        val localRaw = readLocalSnapshot(user.uid)
        val localSnapshot = ensureDefaultCardholder(localRaw ?: defaultSnapshot())
        val localOnboarding = readLocalOnboarding(user.uid) ?: localSnapshot.cards.isNotEmpty()
        _snapshot.value = localSnapshot
        _onboardingCompleted.value = localOnboarding

        if (!canSyncToCloud(user)) {
            _lastSyncError.value = null
            return Result.success(localSnapshot)
        }

        _isSyncing.value = true
        return try {
            val remoteResult = firestoreApi!!.fetchPortfolio(user.uid, user.idToken!!)
            if (remoteResult.isFailure) {
                _lastSyncError.value = remoteResult.exceptionOrNull()?.message
                Result.success(localSnapshot)
            } else {
                val remote = remoteResult.getOrNull()
                val reconciled = when {
                    remote == null -> {
                        if (localRaw != null && (localSnapshot.cards.isNotEmpty() || localSnapshot.updatedAtEpochMs > 0L)) {
                            pushToCloudUnlocked(user, localSnapshot)
                        }
                        localSnapshot
                    }

                    remote.updatedAtEpochMs >= localSnapshot.updatedAtEpochMs || localRaw == null -> {
                        val normalizedRemote = ensureDefaultCardholder(remote)
                        writeLocalSnapshot(user.uid, normalizedRemote)
                        if (normalizedRemote.cards.isNotEmpty() && !localOnboarding) {
                            writeLocalOnboarding(user.uid, true)
                            _onboardingCompleted.value = true
                        }
                        _snapshot.value = normalizedRemote
                        _lastSyncError.value = null
                        normalizedRemote
                    }

                    else -> {
                        pushToCloudUnlocked(user, localSnapshot)
                        localSnapshot
                    }
                }
                Result.success(reconciled)
            }
        } finally {
            _isSyncing.value = false
        }
    }

    /**
     * Explicitly pushes the active user's local snapshot to Cloud Firestore if configured.
     */
    suspend fun syncNow(): Result<Unit> = mutex.withLock {
        val user = activeUser ?: return Result.success(Unit)
        if (!canSyncToCloud(user)) {
            return Result.success(Unit)
        }
        _isSyncing.value = true
        return try {
            val result = firestoreApi!!.savePortfolio(user.uid, user.idToken!!, _snapshot.value)
            _lastSyncError.value = result.exceptionOrNull()?.message
            result
        } finally {
            _isSyncing.value = false
        }
    }

    /**
     * Marks onboarding completed (or resets it) for the active user and persists locally.
     */
    suspend fun setOnboardingCompleted(completed: Boolean) = mutex.withLock {
        val uid = effectiveUid()
        writeLocalOnboarding(uid, completed)
        _onboardingCompleted.value = completed
    }

    /**
     * Clears in-memory state when a user signs out, preserving per-uid local caches on disk.
     */
    fun clearActiveSessionState() {
        activeUser = null
        _activeUid.value = null
        _snapshot.value = defaultSnapshot()
        _onboardingCompleted.value = false
        _lastSyncError.value = null
    }

    suspend fun addCard(card: UserCard) {
        mutateSnapshot { current ->
            val withProfiles = ensureDefaultCardholder(current)
            val fallbackHolderId = withProfiles.cardholders.firstOrNull { it.isDefault }?.id
                ?: withProfiles.cardholders.first().id
            val normalizedCard = card.copy(
                cardholderId = card.cardholderId.ifBlank { fallbackHolderId },
                addedAtEpochMs = if (card.addedAtEpochMs == 0L) clock() else card.addedAtEpochMs,
            )
            val updatedCards = if (withProfiles.cards.any { it.id == normalizedCard.id }) {
                withProfiles.cards.map { if (it.id == normalizedCard.id) normalizedCard else it }
            } else {
                withProfiles.cards + normalizedCard
            }
            withProfiles.copy(cards = updatedCards)
        }
    }

    suspend fun addCards(cards: List<UserCard>) {
        if (cards.isEmpty()) return
        mutateSnapshot { current ->
            val withProfiles = ensureDefaultCardholder(current)
            val fallbackHolderId = withProfiles.cardholders.firstOrNull { it.isDefault }?.id
                ?: withProfiles.cardholders.first().id
            val now = clock()
            val byId = withProfiles.cards.associateBy { it.id }.toMutableMap()
            val orderedIds = withProfiles.cards.map { it.id }.toMutableList()
            for (card in cards) {
                val normalized = card.copy(
                    cardholderId = card.cardholderId.ifBlank { fallbackHolderId },
                    addedAtEpochMs = if (card.addedAtEpochMs == 0L) now else card.addedAtEpochMs,
                )
                if (normalized.id !in byId) {
                    orderedIds.add(normalized.id)
                }
                byId[normalized.id] = normalized
            }
            withProfiles.copy(cards = orderedIds.mapNotNull { byId[it] })
        }
    }

    suspend fun updateCard(card: UserCard) {
        mutateSnapshot { current ->
            val withProfiles = ensureDefaultCardholder(current)
            val exists = withProfiles.cards.any { it.id == card.id }
            val updatedCards = if (exists) {
                withProfiles.cards.map { if (it.id == card.id) card else it }
            } else {
                withProfiles.cards + card
            }
            withProfiles.copy(cards = updatedCards)
        }
    }

    suspend fun removeCard(cardId: String) {
        mutateSnapshot { current ->
            current.copy(
                cards = current.cards.filterNot { it.id == cardId },
                redemptions = current.redemptions.filterNot { it.userCardId == cardId },
            )
        }
    }

    /**
     * Upserts a redemption for `(userCardId, benefitId, periodKey)`.
     * Setting [amountUsed] to `<= 0.0` removes the redemption record for that period.
     */
    suspend fun recordRedemption(
        userCardId: String,
        benefitId: String,
        periodKey: String,
        amountUsed: Double,
        date: String,
        note: String = "",
    ) {
        mutateSnapshot { current ->
            val matches: (RedemptionRecord) -> Boolean = {
                it.userCardId == userCardId && it.benefitId == benefitId && it.periodKey == periodKey
            }
            val updatedRedemptions = if (amountUsed <= 0.0) {
                current.redemptions.filterNot(matches)
            } else {
                val existing = current.redemptions.firstOrNull(matches)
                if (existing != null) {
                    current.redemptions.map { record ->
                        if (matches(record)) {
                            record.copy(
                                amountUsed = amountUsed,
                                usedAtIsoDate = date,
                                note = note,
                            )
                        } else {
                            record
                        }
                    }
                } else {
                    current.redemptions + RedemptionRecord(
                        id = "${userCardId}_${benefitId}_${periodKey}",
                        userCardId = userCardId,
                        benefitId = benefitId,
                        periodKey = periodKey,
                        amountUsed = amountUsed,
                        usedAtIsoDate = date,
                        note = note,
                    )
                }
            }
            current.copy(redemptions = updatedRedemptions)
        }
    }

    /**
     * Removes a specific [RedemptionRecord] by its [redemptionId].
     */
    suspend fun deleteRedemption(redemptionId: String) {
        mutateSnapshot { current ->
            current.copy(
                redemptions = current.redemptions.filterNot { it.id == redemptionId },
            )
        }
    }

    suspend fun toggleEnrolled(
        userCardId: String,
        benefitId: String,
        enrolled: Boolean,
    ) {
        mutateCard(userCardId) { card ->
            val currentOverride = card.benefitOverrides[benefitId] ?: BenefitOverride()
            val updatedOverride = currentOverride.copy(isEnrolled = enrolled)
            card.copy(benefitOverrides = card.benefitOverrides + (benefitId to updatedOverride))
        }
    }

    suspend fun updateBenefitOverride(
        userCardId: String,
        benefitId: String,
        override: BenefitOverride,
    ) {
        mutateCard(userCardId) { card ->
            val updatedHidden = if (override.isHidden) {
                card.hiddenBenefitIds + benefitId
            } else {
                card.hiddenBenefitIds - benefitId
            }
            card.copy(
                benefitOverrides = card.benefitOverrides + (benefitId to override),
                hiddenBenefitIds = updatedHidden,
            )
        }
    }

    suspend fun addCustomBenefit(
        userCardId: String,
        benefit: BenefitTemplate,
    ) {
        mutateCard(userCardId) { card ->
            val updated = if (card.customBenefits.any { it.id == benefit.id }) {
                card.customBenefits.map { if (it.id == benefit.id) benefit else it }
            } else {
                card.customBenefits + benefit
            }
            card.copy(customBenefits = updated)
        }
    }

    suspend fun updateCustomBenefit(
        userCardId: String,
        benefit: BenefitTemplate,
    ) {
        mutateCard(userCardId) { card ->
            val updated = if (card.customBenefits.any { it.id == benefit.id }) {
                card.customBenefits.map { if (it.id == benefit.id) benefit else it }
            } else {
                card.customBenefits + benefit
            }
            card.copy(customBenefits = updated)
        }
    }

    suspend fun deleteCustomBenefit(
        userCardId: String,
        benefitId: String,
    ) {
        mutateSnapshot { current ->
            val updatedCards = current.cards.map { card ->
                if (card.id != userCardId) {
                    card
                } else {
                    card.copy(
                        customBenefits = card.customBenefits.filterNot { it.id == benefitId },
                        benefitOverrides = card.benefitOverrides - benefitId,
                        hiddenBenefitIds = card.hiddenBenefitIds - benefitId,
                    )
                }
            }
            val updatedRedemptions = current.redemptions.filterNot {
                it.userCardId == userCardId && it.benefitId == benefitId
            }
            current.copy(cards = updatedCards, redemptions = updatedRedemptions)
        }
    }

    suspend fun addCardholderProfile(name: String): CardholderProfile {
        val trimmed = name.trim().ifBlank { "Member" }
        var createdProfile: CardholderProfile? = null
        mutateSnapshot { current ->
            val existing = ensureDefaultCardholder(current).cardholders
            val newId = generateCardholderId(existing)
            val profile = CardholderProfile(
                id = newId,
                name = trimmed,
                isDefault = existing.isEmpty(),
            )
            createdProfile = profile
            current.copy(cardholders = existing + profile)
        }
        return createdProfile!!
    }

    suspend fun renameCardholderProfile(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        mutateSnapshot { current ->
            current.copy(
                cardholders = current.cardholders.map { profile ->
                    if (profile.id == id) profile.copy(name = trimmed) else profile
                },
            )
        }
    }

    suspend fun removeCardholderProfile(id: String) {
        mutateSnapshot { current ->
            if (current.cardholders.size <= 1) {
                return@mutateSnapshot current
            }
            val remainingRaw = current.cardholders.filterNot { it.id == id }
            if (remainingRaw.isEmpty()) {
                return@mutateSnapshot current
            }
            val remaining = if (remainingRaw.any { it.isDefault }) {
                remainingRaw
            } else {
                remainingRaw.mapIndexed { index, profile ->
                    if (index == 0) profile.copy(isDefault = true) else profile
                }
            }
            val fallbackId = remaining.firstOrNull { it.isDefault }?.id ?: remaining.first().id
            val reassignedCards = current.cards.map { card ->
                if (card.cardholderId == id) card.copy(cardholderId = fallbackId) else card
            }
            current.copy(
                cardholders = remaining,
                cards = reassignedCards,
            )
        }
    }

    suspend fun updateSettings(settings: RecoupmentSettings) {
        mutateSnapshot { current ->
            current.copy(settings = settings)
        }
    }

    /**
     * Migrates all guest portfolio data (cards, redemptions, cardholder profiles, settings,
     * and onboarding flag) from [fromGuestUid] into [toUser]'s storage and pushes immediately
     * to Cloud Firestore when configured.
     */
    suspend fun migrateGuestData(
        fromGuestUid: String,
        toUser: AuthUser,
    ): Result<PortfolioSnapshot> = mutex.withLock {
        val guestSnapshot = if (_activeUid.value == fromGuestUid) {
            _snapshot.value
        } else {
            readLocalSnapshot(fromGuestUid) ?: _snapshot.value
        }
        val guestOnboarding = if (_activeUid.value == fromGuestUid) {
            _onboardingCompleted.value
        } else {
            readLocalOnboarding(fromGuestUid) ?: guestSnapshot.cards.isNotEmpty()
        }

        val migrated = ensureDefaultCardholder(guestSnapshot).copy(
            updatedAtEpochMs = clock(),
        )

        writeLocalSnapshot(toUser.uid, migrated)
        writeLocalOnboarding(toUser.uid, guestOnboarding)

        if (fromGuestUid != toUser.uid) {
            localStore.remove(portfolioKey(fromGuestUid))
            localStore.remove(onboardingKey(fromGuestUid))
        }

        activeUser = toUser
        _activeUid.value = toUser.uid
        _snapshot.value = migrated
        _onboardingCompleted.value = guestOnboarding

        if (canSyncToCloud(toUser)) {
            _isSyncing.value = true
            try {
                pushToCloudUnlocked(toUser, migrated)
            } finally {
                _isSyncing.value = false
            }
        } else {
            _lastSyncError.value = null
        }

        Result.success(migrated)
    }

    private suspend fun mutateCard(
        userCardId: String,
        transform: (UserCard) -> UserCard,
    ) {
        mutateSnapshot { current ->
            current.copy(
                cards = current.cards.map { card ->
                    if (card.id == userCardId) transform(card) else card
                },
            )
        }
    }

    private suspend fun mutateSnapshot(
        transform: (PortfolioSnapshot) -> PortfolioSnapshot,
    ) = mutex.withLock {
        val uid = effectiveUid()
        val updated = ensureDefaultCardholder(transform(_snapshot.value)).copy(
            updatedAtEpochMs = clock(),
        )
        _snapshot.value = updated
        writeLocalSnapshot(uid, updated)

        val user = activeUser
        if (user != null && canSyncToCloud(user)) {
            _isSyncing.value = true
            try {
                pushToCloudUnlocked(user, updated)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private suspend fun pushToCloudUnlocked(user: AuthUser, snapshot: PortfolioSnapshot) {
        val result = firestoreApi!!.savePortfolio(user.uid, user.idToken!!, snapshot)
        _lastSyncError.value = result.exceptionOrNull()?.message
    }

    private fun effectiveUid(): String {
        val existing = _activeUid.value ?: activeUser?.uid
        if (existing != null) return existing
        val fallbackUid = AuthRepository.GUEST_UID
        activeUser = AuthUser(uid = fallbackUid, displayName = "Guest", isGuest = true)
        _activeUid.value = fallbackUid
        return fallbackUid
    }

    private fun canSyncToCloud(user: AuthUser): Boolean =
        !user.isGuest &&
            firestoreApi != null &&
            firestoreApi.config.isConfigured &&
            !user.idToken.isNullOrBlank()

    private fun readLocalSnapshot(uid: String): PortfolioSnapshot? {
        val raw = localStore.getString(portfolioKey(uid)) ?: return null
        return try {
            json.decodeFromString(PortfolioSnapshot.serializer(), raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeLocalSnapshot(uid: String, snapshot: PortfolioSnapshot) {
        val encoded = json.encodeToString(PortfolioSnapshot.serializer(), snapshot)
        localStore.putString(portfolioKey(uid), encoded)
    }

    private fun readLocalOnboarding(uid: String): Boolean? =
        localStore.getString(onboardingKey(uid))?.toBooleanStrictOrNull()

    private fun writeLocalOnboarding(uid: String, completed: Boolean) {
        localStore.putString(onboardingKey(uid), completed.toString())
    }

    private fun ensureDefaultCardholder(snapshot: PortfolioSnapshot): PortfolioSnapshot =
        if (snapshot.cardholders.isEmpty()) {
            snapshot.copy(
                cardholders = listOf(
                    CardholderProfile(
                        id = DEFAULT_CARDHOLDER_ID,
                        name = DEFAULT_CARDHOLDER_NAME,
                        isDefault = true,
                    ),
                ),
            )
        } else {
            snapshot
        }

    private fun generateCardholderId(existing: List<CardholderProfile>): String {
        val existingIds = existing.mapTo(mutableSetOf()) { it.id }
        var index = existing.size + 1
        while ("p$index" in existingIds) {
            index++
        }
        return "p$index"
    }

    companion object {
        const val DEFAULT_CARDHOLDER_ID: String = "p1"
        const val DEFAULT_CARDHOLDER_NAME: String = "Me"

        fun defaultSnapshot(): PortfolioSnapshot = PortfolioSnapshot(
            cardholders = listOf(
                CardholderProfile(
                    id = DEFAULT_CARDHOLDER_ID,
                    name = DEFAULT_CARDHOLDER_NAME,
                    isDefault = true,
                ),
            ),
        )

        fun portfolioKey(uid: String): String = "recoup.portfolio.$uid"

        fun onboardingKey(uid: String): String = "recoup.onboarding.$uid"
    }
}
