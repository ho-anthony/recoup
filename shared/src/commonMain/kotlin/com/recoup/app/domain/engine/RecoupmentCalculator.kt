package com.recoup.app.domain.engine

import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.BenefitOverride
import com.recoup.app.domain.model.BenefitStatus
import com.recoup.app.domain.model.BenefitTemplate
import com.recoup.app.domain.model.CardScorecard
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.PeriodWindow
import com.recoup.app.domain.model.PortfolioSummary
import com.recoup.app.domain.model.RecoupmentSettings
import com.recoup.app.domain.model.RedemptionRecord
import com.recoup.app.domain.model.UserCard
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.round

/**
 * Core financial calculation engine for Recoup.
 * Produces [CardScorecard] and [PortfolioSummary] with dual valuation (face value vs personal
 * "true value"), anniversary vs calendar recoupment windows, multi-year credit amortization,
 * hidden benefit filtering, and Player 1 / Player 2 cardholder filtering.
 */
object RecoupmentCalculator {

    /**
     * Computes effective annual fee: `(baseAnnualFee + authorizedUserFee - retentionOfferCredit).coerceAtLeast(0.0)`.
     */
    fun effectiveAnnualFee(userCard: UserCard): Double =
        roundCents((userCard.baseAnnualFee + userCard.authorizedUserFee - userCard.retentionOfferCredit).coerceAtLeast(0.0))

    /**
     * Returns all template + custom benefits for [userCard] (including hidden ones).
     * Custom benefits with the same id override template benefits.
     */
    fun allBenefitsForCard(
        userCard: UserCard,
        template: CardTemplate?,
    ): List<BenefitTemplate> {
        val byId = LinkedHashMap<String, BenefitTemplate>()
        template?.benefits?.forEach { byId[it.id] = it }
        userCard.customBenefits.forEach { byId[it.id] = it }
        return byId.values.toList()
    }

    /**
     * Returns whether [benefitId] is currently hidden on [userCard].
     */
    fun isBenefitHidden(userCard: UserCard, benefitId: String): Boolean =
        benefitId in userCard.hiddenBenefitIds || userCard.benefitOverrides[benefitId]?.isHidden == true

    /**
     * Returns hidden benefits for [userCard] so CardDetail UI can display and unhide them.
     */
    fun hiddenBenefitsForCard(
        userCard: UserCard,
        template: CardTemplate?,
    ): List<BenefitTemplate> =
        allBenefitsForCard(userCard, template).filter { isBenefitHidden(userCard, it.id) }

    /**
     * Computes the full [PortfolioSummary] across [cards], optionally filtered to [cardholderFilterId].
     */
    fun calculatePortfolioSummary(
        cards: List<UserCard>,
        templatesById: Map<String, CardTemplate>,
        redemptions: List<RedemptionRecord>,
        settings: RecoupmentSettings,
        referenceDate: LocalDate,
        cardholderFilterId: String? = null,
    ): PortfolioSummary {
        val visibleCards = if (cardholderFilterId.isNullOrBlank()) {
            cards
        } else {
            cards.filter { it.cardholderId == cardholderFilterId }
        }

        val redemptionsByCard = redemptions.groupBy { it.userCardId }
        val scorecards = visibleCards.map { card ->
            calculateCardScorecard(
                userCard = card,
                template = card.templateId?.let { templatesById[it] },
                cardRedemptions = redemptionsByCard[card.id].orEmpty(),
                settings = settings,
                referenceDate = referenceDate,
            )
        }

        val totalFees = roundCents(scorecards.sumOf { it.effectiveAnnualFee })
        val totalFaceRecouped = roundCents(scorecards.sumOf { it.faceValueRecouped })
        val totalTrueRecouped = roundCents(scorecards.sumOf { it.trueValueRecouped })
        val expiringSoonItems = ExpiringSoonEngine.collectExpiringSoon(scorecards)

        return PortfolioSummary(
            totalEffectiveAnnualFees = totalFees,
            totalFaceRecouped = totalFaceRecouped,
            totalTrueRecouped = totalTrueRecouped,
            netFeeFace = roundCents(totalFees - totalFaceRecouped),
            netFeeTrue = roundCents(totalFees - totalTrueRecouped),
            cardScorecards = scorecards,
            expiringSoonItems = expiringSoonItems,
        )
    }

    /**
     * Computes the [CardScorecard] for a single [userCard].
     */
    fun calculateCardScorecard(
        userCard: UserCard,
        template: CardTemplate?,
        cardRedemptions: List<RedemptionRecord>,
        settings: RecoupmentSettings,
        referenceDate: LocalDate,
    ): CardScorecard {
        val window = ResetCycleEngine.recoupmentWindow(
            windowMode = settings.windowMode,
            referenceDate = referenceDate,
            anniversaryMonth = userCard.anniversaryMonth,
            anniversaryDay = userCard.anniversaryDay,
        )
        val redemptionsByBenefit = cardRedemptions
            .filter { it.userCardId == userCard.id }
            .groupBy { it.benefitId }

        val visibleBenefits = allBenefitsForCard(userCard, template)
            .filterNot { isBenefitHidden(userCard, it.id) }

        val creditStatuses = mutableListOf<BenefitStatus>()
        val ongoingPerkStatuses = mutableListOf<BenefitStatus>()

        var totalWindowFaceRecouped = 0.0
        var totalWindowTrueRecouped = 0.0
        var totalAvailableFace = 0.0

        for (benefit in visibleBenefits) {
            val override = userCard.benefitOverrides[benefit.id]
            val benefitRedemptions = redemptionsByBenefit[benefit.id]
                .orEmpty()
                .sortedWith(
                    compareByDescending<RedemptionRecord> { it.usedAtIsoDate }
                        .thenByDescending { it.id },
                )

            val isOngoing = benefit.isNonDollarPerk || benefit.cadence is BenefitCadence.Ongoing
            if (isOngoing) {
                val ongoingResult = evaluateOngoingPerk(
                    benefit = benefit,
                    override = override,
                    redemptions = benefitRedemptions,
                    window = window,
                    referenceDate = referenceDate,
                    userCard = userCard,
                )
                ongoingPerkStatuses.add(ongoingResult.status)
                totalWindowTrueRecouped += ongoingResult.windowTrueRecouped
            } else {
                val creditResult = evaluateDollarCredit(
                    benefit = benefit,
                    override = override,
                    redemptions = benefitRedemptions,
                    window = window,
                    settings = settings,
                    referenceDate = referenceDate,
                    userCard = userCard,
                )
                creditStatuses.add(creditResult.status)
                totalWindowFaceRecouped += creditResult.windowFaceRecouped
                totalWindowTrueRecouped += creditResult.windowTrueRecouped
                totalAvailableFace += creditResult.annualAvailableFace
            }
        }

        val fee = effectiveAnnualFee(userCard)
        val faceRecouped = roundCents(totalWindowFaceRecouped)
        val trueRecouped = roundCents(totalWindowTrueRecouped)

        return CardScorecard(
            userCard = userCard,
            effectiveAnnualFee = fee,
            faceValueRecouped = faceRecouped,
            trueValueRecouped = trueRecouped,
            totalAvailableFaceValue = roundCents(totalAvailableFace),
            netEffectiveFeeFace = roundCents(fee - faceRecouped),
            netEffectiveFeeTrue = roundCents(fee - trueRecouped),
            windowLabel = window.label,
            creditStatuses = creditStatuses,
            ongoingPerkStatuses = ongoingPerkStatuses,
        )
    }

    private data class BenefitEvaluation(
        val status: BenefitStatus,
        val windowFaceRecouped: Double,
        val windowTrueRecouped: Double,
        val annualAvailableFace: Double,
    )

    private fun evaluateOngoingPerk(
        benefit: BenefitTemplate,
        override: BenefitOverride?,
        redemptions: List<RedemptionRecord>,
        window: PeriodWindow,
        referenceDate: LocalDate,
        userCard: UserCard,
    ): BenefitEvaluation {
        val currentPeriod = ResetCycleEngine.currentPeriod(
            cadence = BenefitCadence.Ongoing,
            referenceDate = referenceDate,
            anniversaryMonth = userCard.anniversaryMonth,
            anniversaryDay = userCard.anniversaryDay,
        )
        val hasRedemptionInWindow = redemptions.any { isRedemptionInDateRange(it, window.startDate, window.endDate) }
        val isEnrolled = if (benefit.enrollmentRequired) {
            override?.isEnrolled == true
        } else {
            true
        }
        val personalVal = (override?.personalValuationOverride ?: 0.0).coerceAtLeast(0.0)
        val countsTowardTrueValue = personalVal > 0.0 && (isEnrolled || hasRedemptionInWindow)
        val trueValueUsed = if (countsTowardTrueValue) roundCents(personalVal) else 0.0

        val status = BenefitStatus(
            benefit = benefit,
            currentPeriod = currentPeriod,
            faceAllowance = 0.0,
            faceUsed = 0.0,
            trueValueMax = roundCents(personalVal),
            trueValueUsed = trueValueUsed,
            isEnrolled = isEnrolled,
            isFullyUsed = hasRedemptionInWindow,
            isExpiringSoon = false,
            daysRemaining = currentPeriod.daysRemaining,
            personalNotes = override?.personalNotes.orEmpty(),
            pastRedemptions = redemptions,
        )
        return BenefitEvaluation(
            status = status,
            windowFaceRecouped = 0.0,
            windowTrueRecouped = trueValueUsed,
            annualAvailableFace = 0.0,
        )
    }

    private fun evaluateDollarCredit(
        benefit: BenefitTemplate,
        override: BenefitOverride?,
        redemptions: List<RedemptionRecord>,
        window: PeriodWindow,
        settings: RecoupmentSettings,
        referenceDate: LocalDate,
        userCard: UserCard,
    ): BenefitEvaluation {
        val cadence = benefit.cadence
        val customFace = override?.customFaceValue?.coerceAtLeast(0.0)
        val isEnrolled = if (benefit.enrollmentRequired) override?.isEnrolled == true else true

        if (cadence is BenefitCadence.MultiYear) {
            return evaluateMultiYearCredit(
                benefit = benefit,
                cadence = cadence,
                override = override,
                redemptions = redemptions,
                window = window,
                settings = settings,
                referenceDate = referenceDate,
                userCard = userCard,
                isEnrolled = isEnrolled,
            )
        }

        val currentPeriod = ResetCycleEngine.currentPeriod(
            cadence = cadence,
            referenceDate = referenceDate,
            anniversaryMonth = userCard.anniversaryMonth,
            anniversaryDay = userCard.anniversaryDay,
            allowanceOverride = customFace,
        )

        val currentFaceAllowance = roundCents(currentPeriod.totalAllowance.coerceAtLeast(0.0))
        val currentPeriodFaceUsed = roundCents(
            redemptions
                .filter { it.periodKey == currentPeriod.periodKey }
                .sumOf { it.amountUsed.coerceAtLeast(0.0) }
                .coerceAtMost(currentFaceAllowance),
        )
        val currentTrueMax = roundCents(
            (override?.personalValuationOverride ?: currentFaceAllowance).coerceAtLeast(0.0),
        )
        val currentTrueUsed = roundCents(
            scaleTrueValue(
                faceUsed = currentPeriodFaceUsed,
                faceAllowance = currentFaceAllowance,
                personalVal = override?.personalValuationOverride,
            ),
        )

        // Aggregate across all cadence periods overlapping the active recoupment window.
        val overlappingPeriods = ResetCycleEngine.periodsOverlappingWindow(
            cadence = cadence,
            windowStart = window.startDate,
            windowEnd = window.endDate,
            anniversaryMonth = userCard.anniversaryMonth,
            anniversaryDay = userCard.anniversaryDay,
            referenceDate = referenceDate,
            allowanceOverride = customFace,
        )
        val overlappingByKey = overlappingPeriods.associateBy { it.periodKey }

        var windowFaceSum = 0.0
        var windowTrueSum = 0.0

        for ((periodKey, period) in overlappingByKey) {
            val periodAllowance = period.totalAllowance.coerceAtLeast(0.0)
            if (periodAllowance <= 0.0) continue

            val periodFaceUsed = redemptions
                .filter { record ->
                    record.periodKey == periodKey &&
                        isRedemptionInWindowForPeriod(record, window.startDate, window.endDate)
                }
                .sumOf { it.amountUsed.coerceAtLeast(0.0) }
                .coerceAtMost(periodAllowance)

            if (periodFaceUsed > 0.0) {
                windowFaceSum += periodFaceUsed
                windowTrueSum += scaleTrueValue(
                    faceUsed = periodFaceUsed,
                    faceAllowance = periodAllowance,
                    personalVal = override?.personalValuationOverride,
                )
            }
        }

        val annualAvailableFace = annualFaceValueFor(
            cadence = cadence,
            customFaceValue = customFace,
            amortizeMultiYear = settings.amortizeMultiYearCredits,
        )

        val isFullyUsed = currentFaceAllowance > 0.0 && currentPeriodFaceUsed >= currentFaceAllowance - 0.005
        val expiringSoon = ExpiringSoonEngine.isExpiringSoon(
            cadence = cadence,
            faceAllowance = currentFaceAllowance,
            faceUsed = currentPeriodFaceUsed,
            daysRemaining = currentPeriod.daysRemaining,
            isFullyUsed = isFullyUsed,
        )

        val status = BenefitStatus(
            benefit = benefit,
            currentPeriod = currentPeriod,
            faceAllowance = currentFaceAllowance,
            faceUsed = currentPeriodFaceUsed,
            trueValueMax = currentTrueMax,
            trueValueUsed = currentTrueUsed,
            isEnrolled = isEnrolled,
            isFullyUsed = isFullyUsed,
            isExpiringSoon = expiringSoon,
            daysRemaining = currentPeriod.daysRemaining,
            personalNotes = override?.personalNotes.orEmpty(),
            pastRedemptions = redemptions,
        )

        return BenefitEvaluation(
            status = status,
            windowFaceRecouped = roundCents(windowFaceSum),
            windowTrueRecouped = roundCents(windowTrueSum),
            annualAvailableFace = roundCents(annualAvailableFace),
        )
    }

    private fun evaluateMultiYearCredit(
        benefit: BenefitTemplate,
        cadence: BenefitCadence.MultiYear,
        override: BenefitOverride?,
        redemptions: List<RedemptionRecord>,
        window: PeriodWindow,
        settings: RecoupmentSettings,
        referenceDate: LocalDate,
        userCard: UserCard,
        isEnrolled: Boolean,
    ): BenefitEvaluation {
        val cycleYears = cadence.cycleYears.coerceAtLeast(1)
        val cycleFaceTotal = (override?.customFaceValue ?: cadence.amount).coerceAtLeast(0.0)
        val currentPeriod = ResetCycleEngine.currentPeriod(
            cadence = cadence,
            referenceDate = referenceDate,
            anniversaryMonth = userCard.anniversaryMonth,
            anniversaryDay = userCard.anniversaryDay,
            allowanceOverride = cycleFaceTotal,
        )

        // Lookback window covering the last `cycleYears` years up to `referenceDate` (and any redemption in active window).
        val lookbackEnd = maxOf(window.endDate, referenceDate)
        val lookbackStart = ResetCycleEngine.safeLocalDate(
            year = referenceDate.year - cycleYears,
            month = referenceDate.monthNumber,
            day = referenceDate.dayOfMonth,
        ).plus(DatePeriod(days = 1))

        val cycleRedeemed = redemptions
            .filter { record ->
                val parsed = parseIsoDateOrNull(record.usedAtIsoDate)
                if (parsed != null) {
                    parsed in lookbackStart..lookbackEnd
                } else {
                    val keyYear = record.periodKey.removePrefix("MY-").toIntOrNull()
                    keyYear != null && keyYear in (referenceDate.year - cycleYears + 1)..referenceDate.year
                }
            }
            .sumOf { it.amountUsed.coerceAtLeast(0.0) }
            .coerceAtMost(cycleFaceTotal)

        val inWindowRedeemed = redemptions
            .filter { isRedemptionInWindowForPeriod(it, window.startDate, window.endDate) }
            .sumOf { it.amountUsed.coerceAtLeast(0.0) }
            .coerceAtMost(cycleFaceTotal)

        val personalCycleVal = override?.personalValuationOverride?.coerceAtLeast(0.0)

        val effectiveAllowance: Double
        val effectiveUsed: Double
        val effectiveTrueMax: Double
        val effectiveTrueUsed: Double

        if (settings.amortizeMultiYearCredits) {
            effectiveAllowance = roundCents(cycleFaceTotal / cycleYears)
            effectiveUsed = roundCents((cycleRedeemed / cycleYears).coerceAtMost(effectiveAllowance))
            effectiveTrueMax = roundCents((personalCycleVal ?: cycleFaceTotal) / cycleYears)
            val fullCycleTrueUsed = scaleTrueValue(
                faceUsed = cycleRedeemed,
                faceAllowance = cycleFaceTotal,
                personalVal = personalCycleVal,
            )
            effectiveTrueUsed = roundCents(fullCycleTrueUsed / cycleYears)
        } else {
            effectiveAllowance = roundCents(cycleFaceTotal)
            effectiveUsed = roundCents(inWindowRedeemed)
            effectiveTrueMax = roundCents(personalCycleVal ?: cycleFaceTotal)
            effectiveTrueUsed = roundCents(
                scaleTrueValue(
                    faceUsed = inWindowRedeemed,
                    faceAllowance = cycleFaceTotal,
                    personalVal = personalCycleVal,
                ),
            )
        }

        val isFullyUsed = cycleFaceTotal > 0.0 && cycleRedeemed >= cycleFaceTotal - 0.005
        val expiringSoon = ExpiringSoonEngine.isExpiringSoon(
            cadence = cadence,
            faceAllowance = effectiveAllowance,
            faceUsed = effectiveUsed,
            daysRemaining = currentPeriod.daysRemaining,
            isFullyUsed = isFullyUsed,
        )

        val status = BenefitStatus(
            benefit = benefit,
            currentPeriod = currentPeriod,
            faceAllowance = effectiveAllowance,
            faceUsed = effectiveUsed,
            trueValueMax = effectiveTrueMax,
            trueValueUsed = effectiveTrueUsed,
            isEnrolled = isEnrolled,
            isFullyUsed = isFullyUsed,
            isExpiringSoon = expiringSoon,
            daysRemaining = currentPeriod.daysRemaining,
            personalNotes = override?.personalNotes.orEmpty(),
            pastRedemptions = redemptions,
        )

        return BenefitEvaluation(
            status = status,
            windowFaceRecouped = effectiveUsed,
            windowTrueRecouped = effectiveTrueUsed,
            annualAvailableFace = effectiveAllowance,
        )
    }

    private fun annualFaceValueFor(
        cadence: BenefitCadence,
        customFaceValue: Double?,
        amortizeMultiYear: Boolean,
    ): Double {
        if (customFaceValue == null) return cadence.annualFaceValue(amortizeMultiYear)
        return when (cadence) {
            is BenefitCadence.Monthly -> customFaceValue * 12.0
            is BenefitCadence.Quarterly -> customFaceValue * 4.0
            is BenefitCadence.SemiAnnual -> customFaceValue * 2.0
            is BenefitCadence.CalendarYear -> customFaceValue
            is BenefitCadence.AnniversaryYear -> customFaceValue
            is BenefitCadence.MultiYear -> if (amortizeMultiYear && cadence.cycleYears > 0) {
                customFaceValue / cadence.cycleYears
            } else {
                customFaceValue
            }
            BenefitCadence.Ongoing -> 0.0
        }
    }

    private fun scaleTrueValue(
        faceUsed: Double,
        faceAllowance: Double,
        personalVal: Double?,
    ): Double {
        if (faceUsed <= 0.0 || faceAllowance <= 0.0) return 0.0
        if (personalVal == null) return faceUsed
        val sanitizedPersonal = personalVal.coerceAtLeast(0.0)
        return faceUsed * (sanitizedPersonal / faceAllowance)
    }

    private fun isRedemptionInWindowForPeriod(
        record: RedemptionRecord,
        windowStart: LocalDate,
        windowEnd: LocalDate,
    ): Boolean {
        val parsed = parseIsoDateOrNull(record.usedAtIsoDate)
        return if (parsed != null) {
            parsed in windowStart..windowEnd
        } else {
            true
        }
    }

    private fun isRedemptionInDateRange(
        record: RedemptionRecord,
        startDate: LocalDate,
        endDate: LocalDate,
    ): Boolean {
        val parsed = parseIsoDateOrNull(record.usedAtIsoDate) ?: return false
        return parsed in startDate..endDate
    }

    internal fun parseIsoDateOrNull(isoDate: String): LocalDate? =
        runCatching { LocalDate.parse(isoDate.trim()) }.getOrNull()

    internal fun roundCents(value: Double): Double = round(value * 100.0) / 100.0
}
