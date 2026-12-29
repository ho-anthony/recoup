package com.recoup.app.state

import com.recoup.app.domain.model.AuthState
import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.BenefitCategory
import com.recoup.app.domain.model.BenefitStatus
import com.recoup.app.domain.model.BenefitTemplate
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.CardScorecard
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.CardholderProfile
import com.recoup.app.domain.model.PortfolioSummary
import com.recoup.app.domain.model.RecoupmentSettings
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.domain.model.ThemeMode
import kotlinx.datetime.LocalDate

enum class AppRoute {
    AUTH,
    ONBOARDING,
    MAIN,
}

enum class MainTab {
    OVERVIEW,
    EXPIRING_SOON,
    CARDS,
    SETTINGS,
}

data class OnboardingCardDraft(
    val template: CardTemplate,
    val cardholderId: String,
    val anniversaryMonth: Int,
    val anniversaryDay: Int,
    val customName: String = template.name,
    val authorizedUserFee: Double = 0.0,
    val retentionOfferCredit: Double = 0.0,
)

data class CustomCardDraft(
    val name: String,
    val issuer: String,
    val annualFee: Double,
    val authorizedUserFee: Double = 0.0,
    val retentionOfferCredit: Double = 0.0,
    val cardholderId: String,
    val anniversaryMonth: Int,
    val anniversaryDay: Int,
    val accentColorHex: String = "#1E293B",
    val secondaryColorHex: String = "#475569",
    val finish: CardFinish = CardFinish.OBSIDIAN,
)

data class CustomBenefitDraft(
    val id: String? = null,
    val title: String,
    val shortSummary: String,
    val category: BenefitCategory,
    val cadence: BenefitCadence,
    val isNonDollarPerk: Boolean = false,
    val enrollmentRequired: Boolean = false,
    val howToTriggerSteps: List<String> = emptyList(),
    val qualifyingMerchants: List<String> = emptyList(),
    val finePrintGotchas: List<String> = emptyList(),
    val officialTermsUrl: String = "",
)

data class SelectedBenefitRef(
    val userCardId: String,
    val benefitId: String,
)

data class RecoupUiState(
    val authState: AuthState = AuthState.Loading,
    val route: AppRoute = AppRoute.AUTH,
    val activeTab: MainTab = MainTab.OVERVIEW,
    val catalog: List<CardTemplate> = emptyList(),
    val catalogSearchQuery: String = "",
    val portfolio: PortfolioSummary = PortfolioSummary(
        totalEffectiveAnnualFees = 0.0,
        totalFaceRecouped = 0.0,
        totalTrueRecouped = 0.0,
        netFeeFace = 0.0,
        netFeeTrue = 0.0,
        cardScorecards = emptyList(),
        expiringSoonItems = emptyList(),
    ),
    val cardholderProfiles: List<CardholderProfile> = emptyList(),
    val selectedCardholderFilterId: String? = null,
    val settings: RecoupmentSettings = RecoupmentSettings(),
    val selectedCardId: String? = null,
    val selectedCardHiddenBenefits: List<BenefitTemplate> = emptyList(),
    val selectedBenefitRef: SelectedBenefitRef? = null,
    val selectedBenefitStatus: BenefitStatus? = null,
    val selectedBenefitCardName: String? = null,
    val showOnlyUnusedExpiring: Boolean = true,
    val showAllUnusedInExpiring: Boolean = false,
    val isFirebaseConfigured: Boolean = false,
    val isSyncing: Boolean = false,
    val statusBanner: String? = null,
    val authError: String? = null,
    val referenceDate: LocalDate = LocalDate(2026, 12, 28),
) {
    val selectedCardScorecard: CardScorecard?
        get() = selectedCardId?.let { id ->
            portfolio.cardScorecards.firstOrNull { it.userCard.id == id }
        }

    val cardholderNamesById: Map<String, String>
        get() = cardholderProfiles.associate { it.id to it.name }

    val defaultCardholderId: String
        get() = cardholderProfiles.firstOrNull { it.isDefault }?.id
            ?: cardholderProfiles.firstOrNull()?.id
            ?: "p1"
}

interface RecoupActions {
    // Auth
    fun signInWithEmail(email: String, password: String)
    fun signUpWithEmail(email: String, password: String, displayName: String)
    fun signInWithGoogle(idToken: String? = null)
    fun enterGuestMode()
    fun upgradeGuestToAccount(email: String, password: String, displayName: String)
    fun signOut()
    fun clearAuthError()

    // Onboarding
    fun completeOnboarding(
        selectedCards: List<OnboardingCardDraft>,
        customCards: List<CustomCardDraft> = emptyList(),
        skipForNow: Boolean = false,
    )

    // Navigation & Filters
    fun selectTab(tab: MainTab)
    fun selectCardholderFilter(cardholderId: String?)
    fun openCardDetail(cardId: String)
    fun closeCardDetail()
    fun openBenefitDetail(userCardId: String, benefitId: String)
    fun closeBenefitDetail()
    fun updateCatalogSearch(query: String)
    fun toggleShowAllUnusedExpiring(showAll: Boolean)
    fun dismissBanner()

    // Portfolio & Card Mutations
    fun addCardFromTemplate(draft: OnboardingCardDraft)
    fun addCustomCard(draft: CustomCardDraft)
    fun updateCardFeesAndMeta(
        cardId: String,
        customName: String,
        cardholderId: String,
        baseAnnualFee: Double,
        authorizedUserFee: Double,
        retentionOfferCredit: Double,
        anniversaryMonth: Int,
        anniversaryDay: Int,
    )
    fun deleteCard(cardId: String)

    // Benefit Tracking & Detail Sheet
    fun quickToggleBenefitUsed(userCardId: String, benefitId: String)
    fun setBenefitAmountUsed(
        userCardId: String,
        benefitId: String,
        amountUsed: Double,
        note: String = "",
    )
    fun toggleBenefitEnrolled(userCardId: String, benefitId: String, enrolled: Boolean)
    fun updateBenefitValuationAndNotes(
        userCardId: String,
        benefitId: String,
        personalValuation: Double?,
        personalNotes: String,
        customFaceValue: Double? = null,
    )
    fun setBenefitHidden(userCardId: String, benefitId: String, hidden: Boolean)
    fun saveCustomBenefit(userCardId: String, draft: CustomBenefitDraft)
    fun deleteCustomBenefit(userCardId: String, benefitId: String)

    // Per-period History
    fun deleteRedemptionRecord(redemptionId: String)

    // Cardholders & Settings
    fun addCardholderProfile(name: String)
    fun renameCardholderProfile(id: String, name: String)
    fun removeCardholderProfile(id: String)
    fun setWindowMode(mode: RecoupmentWindowMode)
    fun setAmortizeMultiYear(amortize: Boolean)
    fun setThemeMode(mode: ThemeMode)
    fun refreshCatalogFromCloud()
    fun exportExpiringIcs()
    fun openExternalUrl(url: String)
}
