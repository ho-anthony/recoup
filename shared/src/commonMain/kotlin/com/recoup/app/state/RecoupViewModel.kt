package com.recoup.app.state

import com.recoup.app.data.catalog.Curated2026Catalog
import com.recoup.app.data.firebase.FirebaseAuthApi
import com.recoup.app.data.firebase.FirebaseConfig
import com.recoup.app.data.firebase.FirestoreApi
import com.recoup.app.data.firebase.createFirebaseHttpClient
import com.recoup.app.data.repository.AuthRepository
import com.recoup.app.data.repository.CatalogRepository
import com.recoup.app.data.repository.PortfolioRepository
import com.recoup.app.domain.engine.ExpiringSoonEngine
import com.recoup.app.domain.engine.IcsCalendarExporter
import com.recoup.app.domain.engine.RecoupmentCalculator
import com.recoup.app.domain.engine.ResetCycleEngine
import com.recoup.app.domain.model.AuthState
import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.BenefitOverride
import com.recoup.app.domain.model.BenefitStatus
import com.recoup.app.domain.model.BenefitTemplate
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.domain.model.ThemeMode
import com.recoup.app.domain.model.UserCard
import com.recoup.app.platform.PlatformFileExporter
import com.recoup.app.platform.PlatformLocalStore
import com.recoup.app.platform.PlatformUrlOpener
import com.recoup.app.platform.createPlatformFileExporter
import com.recoup.app.platform.createPlatformLocalStore
import com.recoup.app.platform.createPlatformUrlOpener
import com.recoup.app.platform.currentLocalDate
import com.recoup.app.platform.currentTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * Shared Compose Multiplatform state holder and action dispatcher for Recoup.
 *
 * Bridges [AuthRepository], [PortfolioRepository], [CatalogRepository], the pure recoupment
 * calculation engines, and platform capabilities into a single reactive [uiState] stream.
 */
class RecoupViewModel(
    private val authRepository: AuthRepository,
    private val portfolioRepository: PortfolioRepository,
    private val catalogRepository: CatalogRepository,
    private val urlOpener: PlatformUrlOpener,
    private val fileExporter: PlatformFileExporter,
    private val isFirebaseConfigured: Boolean = false,
    private val dateProvider: () -> LocalDate = { currentLocalDate() },
    private val clockMillis: () -> Long = { currentTimeMillis() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    autoRestoreSession: Boolean = true,
) : RecoupActions {

    private data class UiNavState(
        val activeTab: MainTab = MainTab.OVERVIEW,
        val catalogSearchQuery: String = "",
        val selectedCardholderFilterId: String? = null,
        val selectedCardId: String? = null,
        val selectedBenefitRef: SelectedBenefitRef? = null,
        val showOnlyUnusedExpiring: Boolean = true,
        val showAllUnusedInExpiring: Boolean = false,
        val statusBanner: String? = null,
        val authError: String? = null,
    )

    private var idSequence: Long = 1L
    private val _navState = MutableStateFlow(UiNavState())
    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<RecoupUiState> = _uiState.asStateFlow()

    init {
        observeStateSources()
        if (autoRestoreSession) {
            restoreSession()
        }
    }

    /**
     * Restores any previously persisted Guest or Authenticated session and loads its portfolio.
     */
    fun restoreSession() {
        scope.launch {
            val state = authRepository.restoreSession()
            val user = state.currentUser
            if (user != null) {
                portfolioRepository.loadForUser(user)
            } else {
                portfolioRepository.clearActiveSessionState()
            }
            recomputeState()
        }
    }

    // -------------------------------------------------------------------------
    // Auth Actions
    // -------------------------------------------------------------------------

    override fun signInWithEmail(email: String, password: String) {
        updateNav { it.copy(authError = null) }
        scope.launch {
            val result = authRepository.signInWithEmail(email, password)
            result.fold(
                onSuccess = { user ->
                    portfolioRepository.loadForUser(user)
                    updateNav {
                        it.copy(
                            activeTab = MainTab.OVERVIEW,
                            selectedCardId = null,
                            selectedBenefitRef = null,
                            selectedCardholderFilterId = null,
                            authError = null,
                            statusBanner = "Signed in as ${user.displayName ?: user.email ?: "Member"}",
                        )
                    }
                },
                onFailure = { error ->
                    updateNav { it.copy(authError = error.message ?: "Unable to sign in.") }
                },
            )
        }
    }

    override fun signUpWithEmail(email: String, password: String, displayName: String) {
        updateNav { it.copy(authError = null) }
        scope.launch {
            val result = authRepository.signUpWithEmail(
                email = email,
                password = password,
                displayName = displayName.trim().takeIf { it.isNotBlank() },
            )
            result.fold(
                onSuccess = { user ->
                    portfolioRepository.loadForUser(user)
                    updateNav {
                        it.copy(
                            activeTab = MainTab.OVERVIEW,
                            selectedCardId = null,
                            selectedBenefitRef = null,
                            selectedCardholderFilterId = null,
                            authError = null,
                            statusBanner = "Welcome, ${user.displayName ?: user.email ?: "Member"}!",
                        )
                    }
                },
                onFailure = { error ->
                    updateNav { it.copy(authError = error.message ?: "Unable to create account.") }
                },
            )
        }
    }

    override fun signInWithGoogle(idToken: String?) {
        updateNav { it.copy(authError = null) }
        scope.launch {
            val resolvedToken = if (idToken == null && isFirebaseConfigured) {
                com.recoup.app.platform.requestGoogleIdToken().getOrElse { err ->
                    updateNav { it.copy(authError = err.message ?: "Google Sign-In failed.") }
                    return@launch
                }
            } else {
                idToken
            }
            val wasGuest = authRepository.currentUser?.isGuest == true
            val result = if (wasGuest) {
                authRepository.upgradeGuestWithGoogle(
                    googleIdToken = resolvedToken,
                    portfolioRepository = portfolioRepository,
                )
            } else {
                authRepository.signInWithGoogle(googleIdToken = resolvedToken).onSuccess { user ->
                    portfolioRepository.loadForUser(user)
                }
            }
            result.fold(
                onSuccess = { user ->
                    val msg = if (wasGuest) {
                        "Upgraded to Google account (${user.email ?: user.displayName}). All data preserved."
                    } else {
                        "Signed in with Google as ${user.displayName ?: user.email}"
                    }
                    updateNav {
                        it.copy(
                            authError = null,
                            statusBanner = msg,
                        )
                    }
                },
                onFailure = { error ->
                    updateNav { it.copy(authError = error.message ?: "Google Sign-In failed.") }
                },
            )
        }
    }

    override fun enterGuestMode() {
        val guest = authRepository.enterGuestMode()
        portfolioRepository.loadLocal(guest.uid)
        updateNav {
            it.copy(
                activeTab = MainTab.OVERVIEW,
                selectedCardId = null,
                selectedBenefitRef = null,
                selectedCardholderFilterId = null,
                authError = null,
                statusBanner = "Exploring in Guest Mode — your data stays saved on this device.",
            )
        }
    }

    override fun upgradeGuestToAccount(email: String, password: String, displayName: String) {
        updateNav { it.copy(authError = null) }
        scope.launch {
            val result = authRepository.upgradeGuestToAccount(
                email = email,
                password = password,
                displayName = displayName.trim().takeIf { it.isNotBlank() },
                portfolioRepository = portfolioRepository,
            )
            result.fold(
                onSuccess = { user ->
                    updateNav {
                        it.copy(
                            authError = null,
                            statusBanner = "Upgraded to ${user.email ?: user.displayName}! All cards & redemptions preserved.",
                        )
                    }
                },
                onFailure = { error ->
                    updateNav { it.copy(authError = error.message ?: "Unable to upgrade guest account.") }
                },
            )
        }
    }

    override fun signOut() {
        authRepository.signOut()
        portfolioRepository.clearActiveSessionState()
        _navState.value = UiNavState(statusBanner = "Signed out.")
        recomputeState()
    }

    override fun clearAuthError() {
        updateNav { it.copy(authError = null) }
    }

    // -------------------------------------------------------------------------
    // Onboarding
    // -------------------------------------------------------------------------

    override fun completeOnboarding(
        selectedCards: List<OnboardingCardDraft>,
        customCards: List<CustomCardDraft>,
        skipForNow: Boolean,
    ) {
        scope.launch {
            val defaultHolderId = uiState.value.defaultCardholderId
            val cardsToAdd = if (skipForNow) {
                emptyList()
            } else {
                buildList {
                    selectedCards.forEach { draft ->
                        add(userCardFromTemplateDraft(draft, defaultHolderId))
                    }
                    customCards.forEach { draft ->
                        add(userCardFromCustomDraft(draft, defaultHolderId))
                    }
                }
            }
            if (cardsToAdd.isNotEmpty()) {
                portfolioRepository.addCards(cardsToAdd)
            }
            portfolioRepository.setOnboardingCompleted(true)
            val banner = when {
                skipForNow || cardsToAdd.isEmpty() -> "Portfolio ready — add your first card anytime."
                cardsToAdd.size == 1 -> "Added ${cardsToAdd.first().customName} to your portfolio."
                else -> "Added ${cardsToAdd.size} cards to your portfolio."
            }
            updateNav {
                it.copy(
                    activeTab = MainTab.OVERVIEW,
                    catalogSearchQuery = "",
                    statusBanner = banner,
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Navigation & Filters
    // -------------------------------------------------------------------------

    override fun selectTab(tab: MainTab) {
        updateNav {
            it.copy(
                activeTab = tab,
                selectedCardId = null,
            )
        }
    }

    override fun selectCardholderFilter(cardholderId: String?) {
        updateNav { it.copy(selectedCardholderFilterId = cardholderId) }
    }

    override fun openCardDetail(cardId: String) {
        updateNav { it.copy(selectedCardId = cardId) }
    }

    override fun closeCardDetail() {
        updateNav { it.copy(selectedCardId = null) }
    }

    override fun openBenefitDetail(userCardId: String, benefitId: String) {
        updateNav { it.copy(selectedBenefitRef = SelectedBenefitRef(userCardId, benefitId)) }
    }

    override fun closeBenefitDetail() {
        updateNav { it.copy(selectedBenefitRef = null) }
    }

    override fun updateCatalogSearch(query: String) {
        updateNav { it.copy(catalogSearchQuery = query) }
    }

    override fun toggleShowAllUnusedExpiring(showAll: Boolean) {
        updateNav { it.copy(showAllUnusedInExpiring = showAll) }
    }

    override fun dismissBanner() {
        updateNav { it.copy(statusBanner = null) }
    }

    // -------------------------------------------------------------------------
    // Portfolio & Card Mutations
    // -------------------------------------------------------------------------

    override fun addCardFromTemplate(draft: OnboardingCardDraft) {
        scope.launch {
            val card = userCardFromTemplateDraft(draft, uiState.value.defaultCardholderId)
            portfolioRepository.addCard(card)
            if (!portfolioRepository.onboardingCompleted.value) {
                portfolioRepository.setOnboardingCompleted(true)
            }
            updateNav {
                it.copy(
                    catalogSearchQuery = "",
                    statusBanner = "Added ${card.customName}.",
                )
            }
        }
    }

    override fun addCustomCard(draft: CustomCardDraft) {
        scope.launch {
            val card = userCardFromCustomDraft(draft, uiState.value.defaultCardholderId)
            portfolioRepository.addCard(card)
            if (!portfolioRepository.onboardingCompleted.value) {
                portfolioRepository.setOnboardingCompleted(true)
            }
            updateNav {
                it.copy(
                    catalogSearchQuery = "",
                    statusBanner = "Added ${card.customName}.",
                )
            }
        }
    }

    override fun updateCardFeesAndMeta(
        cardId: String,
        customName: String,
        cardholderId: String,
        baseAnnualFee: Double,
        authorizedUserFee: Double,
        retentionOfferCredit: Double,
        anniversaryMonth: Int,
        anniversaryDay: Int,
    ) {
        scope.launch {
            val existing = portfolioRepository.snapshot.value.cards.firstOrNull { it.id == cardId }
                ?: return@launch
            val updated = existing.copy(
                customName = customName.trim().ifBlank { existing.customName },
                cardholderId = cardholderId.ifBlank { existing.cardholderId },
                baseAnnualFee = baseAnnualFee.coerceAtLeast(0.0),
                authorizedUserFee = authorizedUserFee.coerceAtLeast(0.0),
                retentionOfferCredit = retentionOfferCredit.coerceAtLeast(0.0),
                anniversaryMonth = anniversaryMonth.coerceIn(1, 12),
                anniversaryDay = anniversaryDay.coerceIn(1, 31),
            )
            portfolioRepository.updateCard(updated)
            updateNav { it.copy(statusBanner = "Updated ${updated.customName}.") }
        }
    }

    override fun deleteCard(cardId: String) {
        scope.launch {
            val name = portfolioRepository.snapshot.value.cards.firstOrNull { it.id == cardId }?.customName
            portfolioRepository.removeCard(cardId)
            updateNav { current ->
                current.copy(
                    selectedCardId = if (current.selectedCardId == cardId) null else current.selectedCardId,
                    selectedBenefitRef = if (current.selectedBenefitRef?.userCardId == cardId) null else current.selectedBenefitRef,
                    statusBanner = if (name != null) "Removed $name." else "Card removed.",
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Benefit Tracking & Detail Sheet
    // -------------------------------------------------------------------------

    override fun quickToggleBenefitUsed(userCardId: String, benefitId: String) {
        scope.launch {
            val snapshot = portfolioRepository.snapshot.value
            val card = snapshot.cards.firstOrNull { it.id == userCardId } ?: return@launch
            val status = findBenefitStatus(card, benefitId) ?: return@launch
            val benefit = status.benefit
            val refDate = dateProvider()

            if (benefit.isNonDollarPerk || benefit.cadence is BenefitCadence.Ongoing) {
                if (benefit.enrollmentRequired) {
                    val currentlyEnrolled = card.benefitOverrides[benefitId]?.isEnrolled == true
                    portfolioRepository.toggleEnrolled(userCardId, benefitId, !currentlyEnrolled)
                } else {
                    val nextAmount = if (status.isFullyUsed) 0.0 else 1.0
                    portfolioRepository.recordRedemption(
                        userCardId = userCardId,
                        benefitId = benefitId,
                        periodKey = status.currentPeriod.periodKey,
                        amountUsed = nextAmount,
                        date = refDate.toString(),
                        note = if (nextAmount > 0.0) "Marked active" else "",
                    )
                }
                return@launch
            }

            if (status.isFullyUsed) {
                // Clear current period redemption (and any prior cycle redemption for MultiYear)
                if (benefit.cadence is BenefitCadence.MultiYear) {
                    val cycleRedemptions = status.pastRedemptions
                    if (cycleRedemptions.isNotEmpty()) {
                        cycleRedemptions.forEach { record ->
                            portfolioRepository.deleteRedemption(record.id)
                        }
                    } else {
                        portfolioRepository.recordRedemption(
                            userCardId = userCardId,
                            benefitId = benefitId,
                            periodKey = status.currentPeriod.periodKey,
                            amountUsed = 0.0,
                            date = refDate.toString(),
                        )
                    }
                } else {
                    portfolioRepository.recordRedemption(
                        userCardId = userCardId,
                        benefitId = benefitId,
                        periodKey = status.currentPeriod.periodKey,
                        amountUsed = 0.0,
                        date = refDate.toString(),
                    )
                }
            } else {
                val fullPeriodAllowance = status.currentPeriod.totalAllowance.coerceAtLeast(0.0)
                portfolioRepository.recordRedemption(
                    userCardId = userCardId,
                    benefitId = benefitId,
                    periodKey = status.currentPeriod.periodKey,
                    amountUsed = fullPeriodAllowance,
                    date = refDate.toString(),
                )
            }
        }
    }

    override fun setBenefitAmountUsed(
        userCardId: String,
        benefitId: String,
        amountUsed: Double,
        note: String,
    ) {
        scope.launch {
            val snapshot = portfolioRepository.snapshot.value
            val card = snapshot.cards.firstOrNull { it.id == userCardId } ?: return@launch
            val template = catalogRepository.findTemplate(card.templateId)
            val benefit = RecoupmentCalculator.allBenefitsForCard(card, template)
                .firstOrNull { it.id == benefitId } ?: return@launch
            val override = card.benefitOverrides[benefitId]
            val refDate = dateProvider()
            val period = ResetCycleEngine.currentPeriod(
                cadence = benefit.cadence,
                referenceDate = refDate,
                anniversaryMonth = card.anniversaryMonth,
                anniversaryDay = card.anniversaryDay,
                allowanceOverride = override?.customFaceValue?.coerceAtLeast(0.0),
            )
            portfolioRepository.recordRedemption(
                userCardId = userCardId,
                benefitId = benefitId,
                periodKey = period.periodKey,
                amountUsed = amountUsed.coerceAtLeast(0.0),
                date = refDate.toString(),
                note = note.trim(),
            )
        }
    }

    override fun toggleBenefitEnrolled(userCardId: String, benefitId: String, enrolled: Boolean) {
        scope.launch {
            portfolioRepository.toggleEnrolled(userCardId, benefitId, enrolled)
        }
    }

    override fun updateBenefitValuationAndNotes(
        userCardId: String,
        benefitId: String,
        personalValuation: Double?,
        personalNotes: String,
        customFaceValue: Double?,
    ) {
        scope.launch {
            val card = portfolioRepository.snapshot.value.cards.firstOrNull { it.id == userCardId }
                ?: return@launch
            val existing = card.benefitOverrides[benefitId] ?: BenefitOverride()
            val updated = existing.copy(
                personalValuationOverride = personalValuation?.coerceAtLeast(0.0),
                personalNotes = personalNotes,
                customFaceValue = customFaceValue?.coerceAtLeast(0.0),
            )
            portfolioRepository.updateBenefitOverride(userCardId, benefitId, updated)
            updateNav { it.copy(statusBanner = "Saved benefit preferences.") }
        }
    }

    override fun setBenefitHidden(userCardId: String, benefitId: String, hidden: Boolean) {
        scope.launch {
            val card = portfolioRepository.snapshot.value.cards.firstOrNull { it.id == userCardId }
                ?: return@launch
            val existing = card.benefitOverrides[benefitId] ?: BenefitOverride()
            portfolioRepository.updateBenefitOverride(
                userCardId = userCardId,
                benefitId = benefitId,
                override = existing.copy(isHidden = hidden),
            )
            if (hidden) {
                updateNav { current ->
                    val closeSheet = current.selectedBenefitRef == SelectedBenefitRef(userCardId, benefitId)
                    current.copy(
                        selectedBenefitRef = if (closeSheet) null else current.selectedBenefitRef,
                        statusBanner = "Benefit hidden. You can restore it anytime from Card Details.",
                    )
                }
            } else {
                updateNav { it.copy(statusBanner = "Benefit restored.") }
            }
        }
    }

    override fun saveCustomBenefit(userCardId: String, draft: CustomBenefitDraft) {
        scope.launch {
            val isOngoing = draft.isNonDollarPerk || draft.cadence is BenefitCadence.Ongoing
            val benefitId = draft.id?.takeIf { it.isNotBlank() } ?: nextId("custom-benefit")
            val template = BenefitTemplate(
                id = benefitId,
                title = draft.title.trim().ifBlank { "Custom Benefit" },
                shortSummary = draft.shortSummary.trim(),
                category = draft.category,
                cadence = draft.cadence,
                isNonDollarPerk = isOngoing,
                enrollmentRequired = draft.enrollmentRequired,
                howToTriggerSteps = draft.howToTriggerSteps.filter { it.isNotBlank() },
                qualifyingMerchants = draft.qualifyingMerchants.filter { it.isNotBlank() },
                finePrintGotchas = draft.finePrintGotchas.filter { it.isNotBlank() },
                officialTermsUrl = draft.officialTermsUrl.trim(),
            )
            if (draft.id != null) {
                portfolioRepository.updateCustomBenefit(userCardId, template)
            } else {
                portfolioRepository.addCustomBenefit(userCardId, template)
            }
            updateNav { it.copy(statusBanner = "Saved ${template.title}.") }
        }
    }

    override fun deleteCustomBenefit(userCardId: String, benefitId: String) {
        scope.launch {
            portfolioRepository.deleteCustomBenefit(userCardId, benefitId)
            updateNav { current ->
                val closeSheet = current.selectedBenefitRef == SelectedBenefitRef(userCardId, benefitId)
                current.copy(
                    selectedBenefitRef = if (closeSheet) null else current.selectedBenefitRef,
                    statusBanner = "Custom benefit deleted.",
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Per-Period History
    // -------------------------------------------------------------------------

    override fun deleteRedemptionRecord(redemptionId: String) {
        scope.launch {
            portfolioRepository.deleteRedemption(redemptionId)
        }
    }

    // -------------------------------------------------------------------------
    // Cardholders & Settings
    // -------------------------------------------------------------------------

    override fun addCardholderProfile(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        scope.launch {
            val profile = portfolioRepository.addCardholderProfile(trimmed)
            updateNav { it.copy(statusBanner = "Added profile \"${profile.name}\".") }
        }
    }

    override fun renameCardholderProfile(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        scope.launch {
            portfolioRepository.renameCardholderProfile(id, trimmed)
        }
    }

    override fun removeCardholderProfile(id: String) {
        scope.launch {
            portfolioRepository.removeCardholderProfile(id)
            updateNav { current ->
                current.copy(
                    selectedCardholderFilterId = if (current.selectedCardholderFilterId == id) {
                        null
                    } else {
                        current.selectedCardholderFilterId
                    },
                )
            }
        }
    }

    override fun setWindowMode(mode: RecoupmentWindowMode) {
        scope.launch {
            val current = portfolioRepository.snapshot.value.settings
            portfolioRepository.updateSettings(current.copy(windowMode = mode))
        }
    }

    override fun setAmortizeMultiYear(amortize: Boolean) {
        scope.launch {
            val current = portfolioRepository.snapshot.value.settings
            portfolioRepository.updateSettings(current.copy(amortizeMultiYearCredits = amortize))
        }
    }

    override fun setThemeMode(mode: ThemeMode) {
        scope.launch {
            val current = portfolioRepository.snapshot.value.settings
            portfolioRepository.updateSettings(current.copy(themeMode = mode))
        }
    }

    override fun refreshCatalogFromCloud() {
        scope.launch {
            val token = authRepository.currentUser?.idToken
            val result = catalogRepository.refreshFromCloud(token)
            result.fold(
                onSuccess = { cards ->
                    val message = if (isFirebaseConfigured) {
                        "Catalog synced (${cards.size} cards)."
                    } else {
                        "Using latest 2026 bundled catalog (${cards.size} cards)."
                    }
                    updateNav { it.copy(statusBanner = message) }
                },
                onFailure = { error ->
                    updateNav { it.copy(statusBanner = "Catalog refresh failed: ${error.message ?: "Unknown error"}") }
                },
            )
        }
    }

    override fun exportExpiringIcs() {
        val state = uiState.value
        val icsContent = IcsCalendarExporter.exportPortfolio(
            summary = state.portfolio,
            referenceDate = dateProvider(),
            includeAllUnused = state.showAllUnusedInExpiring,
        )
        val count = state.portfolio.expiringSoonItems.size
        val exported = fileExporter.exportFile(
            fileName = ICS_FILE_NAME,
            mimeType = "text/calendar;charset=utf-8",
            content = icsContent,
        )
        updateNav {
            it.copy(
                statusBanner = if (exported) {
                    "Exported $ICS_FILE_NAME ($count reminder${if (count == 1) "" else "s"})."
                } else {
                    "Could not export calendar reminders on this device."
                },
            )
        }
    }

    override fun openExternalUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        val opened = urlOpener.openUrl(trimmed)
        if (!opened) {
            updateNav { it.copy(statusBanner = "Unable to open link: $trimmed") }
        }
    }

    // -------------------------------------------------------------------------
    // Reactive State Computation
    // -------------------------------------------------------------------------

    private fun observeStateSources() {
        scope.launch { authRepository.authState.collect { recomputeState() } }
        scope.launch { portfolioRepository.snapshot.collect { recomputeState() } }
        scope.launch { portfolioRepository.onboardingCompleted.collect { recomputeState() } }
        scope.launch { portfolioRepository.isSyncing.collect { recomputeState() } }
        scope.launch { catalogRepository.cards.collect { recomputeState() } }
        scope.launch { catalogRepository.isRefreshing.collect { recomputeState() } }
        scope.launch { _navState.collect { recomputeState() } }
    }

    private fun updateNav(transform: (UiNavState) -> UiNavState) {
        _navState.update(transform)
        recomputeState()
    }

    private fun recomputeState() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): RecoupUiState {
        val authState = authRepository.authState.value
        val snapshot = portfolioRepository.snapshot.value
        val onboardingCompleted = portfolioRepository.onboardingCompleted.value
        val allCatalog = catalogRepository.cards.value
        val nav = _navState.value
        val refDate = dateProvider()

        val route = when (authState) {
            is AuthState.Guest,
            is AuthState.Authenticated,
            -> if (!onboardingCompleted && snapshot.cards.isEmpty()) {
                AppRoute.ONBOARDING
            } else {
                AppRoute.MAIN
            }

            AuthState.Loading,
            AuthState.Unauthenticated,
            is AuthState.Error,
            -> AppRoute.AUTH
        }

        val validFilterId = nav.selectedCardholderFilterId?.takeIf { filterId ->
            snapshot.cardholders.any { it.id == filterId }
        }

        val templatesById = allCatalog.associateBy { it.id }
        val baseSummary = RecoupmentCalculator.calculatePortfolioSummary(
            cards = snapshot.cards,
            templatesById = templatesById,
            redemptions = snapshot.redemptions,
            settings = snapshot.settings,
            referenceDate = refDate,
            cardholderFilterId = validFilterId,
        )
        val effectiveSummary = if (nav.showAllUnusedInExpiring) {
            baseSummary.copy(
                expiringSoonItems = ExpiringSoonEngine.collectExpiringSoon(
                    scorecards = baseSummary.cardScorecards,
                    includeAllUnused = true,
                ),
            )
        } else {
            baseSummary
        }

        val visibleCatalog = filterCatalog(allCatalog, nav.catalogSearchQuery)

        val validSelectedCardId = nav.selectedCardId?.takeIf { id ->
            snapshot.cards.any { it.id == id }
        }
        val selectedCard = validSelectedCardId?.let { id ->
            snapshot.cards.firstOrNull { it.id == id }
        }
        val selectedCardHidden = selectedCard?.let { card ->
            RecoupmentCalculator.hiddenBenefitsForCard(card, card.templateId?.let { templatesById[it] })
        }.orEmpty()

        val benefitRef = nav.selectedBenefitRef
        var selectedBenefitStatus: BenefitStatus? = null
        var selectedBenefitCardName: String? = null
        if (benefitRef != null) {
            val scorecard = effectiveSummary.cardScorecards
                .firstOrNull { it.userCard.id == benefitRef.userCardId }
                ?: snapshot.cards.firstOrNull { it.id == benefitRef.userCardId }?.let { card ->
                    RecoupmentCalculator.calculateCardScorecard(
                        userCard = card,
                        template = card.templateId?.let { templatesById[it] },
                        cardRedemptions = snapshot.redemptions.filter { it.userCardId == card.id },
                        settings = snapshot.settings,
                        referenceDate = refDate,
                    )
                }
            if (scorecard != null) {
                val found = (scorecard.creditStatuses + scorecard.ongoingPerkStatuses)
                    .firstOrNull { it.benefit.id == benefitRef.benefitId }
                if (found != null) {
                    selectedBenefitStatus = found
                    selectedBenefitCardName = scorecard.userCard.customName
                }
            }
        }

        return RecoupUiState(
            authState = authState,
            route = route,
            activeTab = nav.activeTab,
            catalog = visibleCatalog,
            catalogSearchQuery = nav.catalogSearchQuery,
            portfolio = effectiveSummary,
            cardholderProfiles = snapshot.cardholders,
            selectedCardholderFilterId = validFilterId,
            settings = snapshot.settings,
            selectedCardId = validSelectedCardId,
            selectedCardHiddenBenefits = selectedCardHidden,
            selectedBenefitRef = if (selectedBenefitStatus != null) benefitRef else null,
            selectedBenefitStatus = selectedBenefitStatus,
            selectedBenefitCardName = selectedBenefitCardName,
            showOnlyUnusedExpiring = nav.showOnlyUnusedExpiring,
            showAllUnusedInExpiring = nav.showAllUnusedInExpiring,
            isFirebaseConfigured = isFirebaseConfigured,
            isSyncing = portfolioRepository.isSyncing.value || catalogRepository.isRefreshing.value,
            statusBanner = nav.statusBanner,
            authError = nav.authError,
            referenceDate = refDate,
        )
    }

    private fun findBenefitStatus(card: UserCard, benefitId: String): BenefitStatus? {
        val snapshot = portfolioRepository.snapshot.value
        val scorecard = RecoupmentCalculator.calculateCardScorecard(
            userCard = card,
            template = catalogRepository.findTemplate(card.templateId),
            cardRedemptions = snapshot.redemptions.filter { it.userCardId == card.id },
            settings = snapshot.settings,
            referenceDate = dateProvider(),
        )
        return (scorecard.creditStatuses + scorecard.ongoingPerkStatuses)
            .firstOrNull { it.benefit.id == benefitId }
    }

    private fun userCardFromTemplateDraft(
        draft: OnboardingCardDraft,
        defaultHolderId: String,
    ): UserCard {
        val template = draft.template
        return UserCard(
            id = nextId("card"),
            templateId = template.id,
            customName = draft.customName.trim().ifBlank { template.name },
            issuer = template.issuer,
            cardholderId = draft.cardholderId.ifBlank { defaultHolderId },
            baseAnnualFee = template.annualFee,
            authorizedUserFee = draft.authorizedUserFee.coerceAtLeast(0.0),
            retentionOfferCredit = draft.retentionOfferCredit.coerceAtLeast(0.0),
            anniversaryMonth = draft.anniversaryMonth.coerceIn(1, 12),
            anniversaryDay = draft.anniversaryDay.coerceIn(1, 31),
            accentColorHex = template.accentColorHex,
            secondaryColorHex = template.secondaryColorHex,
            cardFinish = template.cardFinish,
            addedAtEpochMs = clockMillis(),
        )
    }

    private fun userCardFromCustomDraft(
        draft: CustomCardDraft,
        defaultHolderId: String,
    ): UserCard = UserCard(
        id = nextId("custom-card"),
        templateId = null,
        customName = draft.name.trim().ifBlank { "Custom Card" },
        issuer = draft.issuer.trim().ifBlank { "Custom Issuer" },
        cardholderId = draft.cardholderId.ifBlank { defaultHolderId },
        baseAnnualFee = draft.annualFee.coerceAtLeast(0.0),
        authorizedUserFee = draft.authorizedUserFee.coerceAtLeast(0.0),
        retentionOfferCredit = draft.retentionOfferCredit.coerceAtLeast(0.0),
        anniversaryMonth = draft.anniversaryMonth.coerceIn(1, 12),
        anniversaryDay = draft.anniversaryDay.coerceIn(1, 31),
        accentColorHex = draft.accentColorHex,
        secondaryColorHex = draft.secondaryColorHex,
        cardFinish = draft.finish,
        addedAtEpochMs = clockMillis(),
    )

    private fun nextId(prefix: String): String {
        val seq = idSequence++
        return "$prefix-${clockMillis()}-$seq"
    }

    private fun filterCatalog(
        cards: List<CardTemplate>,
        query: String,
    ): List<CardTemplate> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return cards

        fun wordsOf(text: String): List<String> =
            text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }

        return cards.mapNotNull { card ->
            val directWords = wordsOf(card.name) + wordsOf(card.issuer) + wordsOf(card.id)
            val benefitWords = card.benefits.flatMap { b ->
                wordsOf(b.title) + wordsOf(b.shortSummary) + b.qualifyingMerchants.flatMap { wordsOf(it) }
            }
            val directMatch = tokens.all { token -> directWords.any { it.startsWith(token) } }
            val anyMatch = directMatch || tokens.all { token ->
                directWords.any { it.startsWith(token) } || benefitWords.any { it.startsWith(token) }
            }
            if (anyMatch) (if (directMatch) 0 else 1) to card else null
        }
            .sortedBy { it.first }
            .map { it.second }
    }

    companion object {
        const val ICS_FILE_NAME: String = "recoup-expiring-credits.ics"

        /**
         * Creates a production-wired [RecoupViewModel] backed by platform storage, URL opener,
         * file exporter, [Curated2026Catalog], and optional Firebase REST integration.
         */
        fun create(
            scope: CoroutineScope,
            firebaseConfig: FirebaseConfig = FirebaseConfig.Unconfigured,
            localStore: PlatformLocalStore = createPlatformLocalStore(),
            urlOpener: PlatformUrlOpener = createPlatformUrlOpener(),
            fileExporter: PlatformFileExporter = createPlatformFileExporter(),
            dateProvider: () -> LocalDate = { currentLocalDate() },
            clockMillis: () -> Long = { currentTimeMillis() },
        ): RecoupViewModel {
            val httpClient = if (firebaseConfig.isConfigured) createFirebaseHttpClient() else null
            val authApi = httpClient?.let { FirebaseAuthApi(firebaseConfig, it) }
            val firestoreApi = httpClient?.let { FirestoreApi(firebaseConfig, it) }
            val portfolioRepo = PortfolioRepository(
                localStore = localStore,
                firestoreApi = firestoreApi,
                clock = clockMillis,
            )
            val authRepo = AuthRepository(
                localStore = localStore,
                firebaseAuthApi = authApi,
                config = firebaseConfig,
                onMigrateGuestData = { fromGuestUid, toUser ->
                    portfolioRepo.migrateGuestData(fromGuestUid, toUser)
                },
            )
            val catalogRepo = CatalogRepository(
                bundledCatalog = { Curated2026Catalog.cards },
                localStore = localStore,
                firestoreApi = firestoreApi,
            )
            return RecoupViewModel(
                authRepository = authRepo,
                portfolioRepository = portfolioRepo,
                catalogRepository = catalogRepo,
                urlOpener = urlOpener,
                fileExporter = fileExporter,
                isFirebaseConfigured = firebaseConfig.isConfigured,
                dateProvider = dateProvider,
                clockMillis = clockMillis,
                scope = scope,
            )
        }
    }
}
