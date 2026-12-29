package com.recoup.app.domain.engine

import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.CardScorecard
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.ExpiringSoonItem
import com.recoup.app.domain.model.RecoupmentSettings
import com.recoup.app.domain.model.RedemptionRecord
import com.recoup.app.domain.model.UserCard
import kotlinx.datetime.LocalDate

/**
 * Computes urgency thresholds and produces urgency-sorted lists of unused or partially used
 * expiring credits across the user's portfolio.
 */
object ExpiringSoonEngine {

    const val MONTHLY_URGENCY_DAYS = 14
    const val QUARTERLY_URGENCY_DAYS = 30
    const val SEMI_ANNUAL_URGENCY_DAYS = 30
    const val ANNUAL_URGENCY_DAYS = 45
    const val MULTI_YEAR_URGENCY_DAYS = 45

    fun urgencyThresholdDays(cadence: BenefitCadence): Int = when (cadence) {
        is BenefitCadence.Monthly -> MONTHLY_URGENCY_DAYS
        is BenefitCadence.Quarterly -> QUARTERLY_URGENCY_DAYS
        is BenefitCadence.SemiAnnual -> SEMI_ANNUAL_URGENCY_DAYS
        is BenefitCadence.CalendarYear -> ANNUAL_URGENCY_DAYS
        is BenefitCadence.AnniversaryYear -> ANNUAL_URGENCY_DAYS
        is BenefitCadence.MultiYear -> MULTI_YEAR_URGENCY_DAYS
        BenefitCadence.Ongoing -> 0
    }

    fun isExpiringSoon(
        cadence: BenefitCadence,
        faceAllowance: Double,
        faceUsed: Double,
        daysRemaining: Int,
        isFullyUsed: Boolean,
    ): Boolean {
        if (cadence is BenefitCadence.Ongoing) return false
        if (isFullyUsed || faceAllowance <= 0.0) return false
        if (faceUsed >= faceAllowance - 0.005) return false
        return daysRemaining <= urgencyThresholdDays(cadence)
    }

    /**
     * Collects and sorts expiring unused/partially-used credits across [scorecards].
     * Sorted by fewest days remaining ascending, then highest remaining dollar value descending,
     * then card name and benefit title ascending for determinism.
     *
     * @param includeAllUnused If true, includes all unused/partially-used credits regardless of urgency threshold.
     */
    fun collectExpiringSoon(
        scorecards: List<CardScorecard>,
        includeAllUnused: Boolean = false,
    ): List<ExpiringSoonItem> {
        return scorecards
            .flatMap { scorecard ->
                scorecard.creditStatuses
                    .filter { status ->
                        if (includeAllUnused) {
                            !status.isFullyUsed && status.faceRemaining > 0.005
                        } else {
                            status.isExpiringSoon
                        }
                    }
                    .map { status ->
                        ExpiringSoonItem(
                            userCardId = scorecard.userCard.id,
                            cardName = scorecard.userCard.customName,
                            issuer = scorecard.userCard.issuer,
                            accentColorHex = scorecard.userCard.accentColorHex,
                            benefitStatus = status,
                        )
                    }
            }
            .sortedWith(
                compareBy<ExpiringSoonItem> { it.benefitStatus.daysRemaining }
                    .thenByDescending { it.benefitStatus.faceRemaining }
                    .thenBy { it.cardName }
                    .thenBy { it.benefitStatus.benefit.title },
            )
    }

    /**
     * Convenience entry point computing urgency-sorted [ExpiringSoonItem]s directly from raw portfolio inputs.
     */
    fun expiringSoonForPortfolio(
        cards: List<UserCard>,
        templatesById: Map<String, CardTemplate>,
        redemptions: List<RedemptionRecord>,
        settings: RecoupmentSettings,
        referenceDate: LocalDate,
        cardholderFilterId: String? = null,
        includeAllUnused: Boolean = false,
    ): List<ExpiringSoonItem> {
        val summary = RecoupmentCalculator.calculatePortfolioSummary(
            cards = cards,
            templatesById = templatesById,
            redemptions = redemptions,
            settings = settings,
            referenceDate = referenceDate,
            cardholderFilterId = cardholderFilterId,
        )
        return if (includeAllUnused) {
            collectExpiringSoon(summary.cardScorecards, includeAllUnused = true)
        } else {
            summary.expiringSoonItems
        }
    }
}
