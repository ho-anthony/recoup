package com.recoup.app.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * Represents the active reset window for a benefit (e.g., Dec 2026, Q4 2026, H2 2026, Cardmember Year).
 */
@Serializable
data class PeriodWindow(
    val periodKey: String,
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val daysRemaining: Int,
    val totalAllowance: Double,
)

/**
 * Calculated status of a single benefit for its current period, including both face value and
 * user-adjusted "true value" recoupment.
 */
@Serializable
data class BenefitStatus(
    val benefit: BenefitTemplate,
    val currentPeriod: PeriodWindow,
    val faceAllowance: Double,
    val faceUsed: Double,
    val trueValueMax: Double,
    val trueValueUsed: Double,
    val isEnrolled: Boolean,
    val isFullyUsed: Boolean,
    val isExpiringSoon: Boolean,
    val daysRemaining: Int,
    val personalNotes: String = "",
    val pastRedemptions: List<RedemptionRecord> = emptyList(),
) {
    val faceRemaining: Double
        get() = (faceAllowance - faceUsed).coerceAtLeast(0.0)

    val progressFraction: Float
        get() = if (faceAllowance > 0.0) {
            (faceUsed / faceAllowance).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * Flattened alert item surfacing an unused or partially used benefit nearing expiration.
 */
@Serializable
data class ExpiringSoonItem(
    val userCardId: String,
    val cardName: String,
    val issuer: String,
    val accentColorHex: String,
    val benefitStatus: BenefitStatus,
)

/**
 * Aggregated recoupment scorecard for a single user credit card across the active recoupment window.
 */
@Serializable
data class CardScorecard(
    val userCard: UserCard,
    val effectiveAnnualFee: Double,
    val faceValueRecouped: Double,
    val trueValueRecouped: Double,
    val totalAvailableFaceValue: Double,
    val netEffectiveFeeFace: Double,
    val netEffectiveFeeTrue: Double,
    val windowLabel: String,
    val creditStatuses: List<BenefitStatus>,
    val ongoingPerkStatuses: List<BenefitStatus>,
) {
    val faceRecoupmentRatio: Float
        get() = if (effectiveAnnualFee > 0.0) {
            (faceValueRecouped / effectiveAnnualFee).toFloat().coerceAtLeast(0f)
        } else if (faceValueRecouped > 0.0) {
            1f
        } else {
            0f
        }

    val trueRecoupmentRatio: Float
        get() = if (effectiveAnnualFee > 0.0) {
            (trueValueRecouped / effectiveAnnualFee).toFloat().coerceAtLeast(0f)
        } else if (trueValueRecouped > 0.0) {
            1f
        } else {
            0f
        }

    val isFeeRecoupedFace: Boolean
        get() = netEffectiveFeeFace <= 0.0

    val isFeeRecoupedTrue: Boolean
        get() = netEffectiveFeeTrue <= 0.0
}

/**
 * Portfolio-level summary across all visible cards (filtered by cardholder if selected).
 */
@Serializable
data class PortfolioSummary(
    val totalEffectiveAnnualFees: Double,
    val totalFaceRecouped: Double,
    val totalTrueRecouped: Double,
    val netFeeFace: Double,
    val netFeeTrue: Double,
    val cardScorecards: List<CardScorecard>,
    val expiringSoonItems: List<ExpiringSoonItem>,
)
