package com.recoup.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Defines how often a credit card benefit resets and its face-value allowance per period.
 */
@Serializable
sealed interface BenefitCadence {

    /**
     * Resets on the 1st of every calendar month.
     * Supports irregular December bonus amounts (e.g., Amex Platinum Uber Cash: $15/mo, $35 in Dec).
     */
    @Serializable
    @SerialName("monthly")
    data class Monthly(
        val amount: Double,
        val decemberAmountOverride: Double? = null,
    ) : BenefitCadence {
        fun amountForMonth(monthNumber: Int): Double =
            if (monthNumber == 12) decemberAmountOverride ?: amount else amount
    }

    /**
     * Resets on calendar quarters (Jan–Mar, Apr–Jun, Jul–Sep, Oct–Dec).
     */
    @Serializable
    @SerialName("quarterly")
    data class Quarterly(
        val amountPerQuarter: Double,
    ) : BenefitCadence

    /**
     * Resets twice per calendar year (Jan–Jun, Jul–Dec).
     */
    @Serializable
    @SerialName("semi_annual")
    data class SemiAnnual(
        val amountPerHalf: Double,
    ) : BenefitCadence

    /**
     * Resets every January 1st for the calendar year.
     */
    @Serializable
    @SerialName("calendar_year")
    data class CalendarYear(
        val amount: Double,
    ) : BenefitCadence

    /**
     * Resets annually on the cardholder's account anniversary date.
     */
    @Serializable
    @SerialName("anniversary_year")
    data class AnniversaryYear(
        val amount: Double,
    ) : BenefitCadence

    /**
     * Resets every [cycleYears] years (e.g., Global Entry / TSA PreCheck every 4 or 4.5/5 years).
     */
    @Serializable
    @SerialName("multi_year")
    data class MultiYear(
        val amount: Double,
        val cycleYears: Int,
    ) : BenefitCadence {
        val annualizedAmount: Double
            get() = if (cycleYears > 0) amount / cycleYears else amount
    }

    /**
     * Non-dollar ongoing perk (e.g., lounge access, hotel elite status, primary rental CDW).
     */
    @Serializable
    @SerialName("ongoing")
    data object Ongoing : BenefitCadence

    /**
     * Annualized face value of this cadence across a 12-month window.
     */
    fun annualFaceValue(amortizeMultiYear: Boolean = true): Double = when (this) {
        is Monthly -> (amount * 11.0) + (decemberAmountOverride ?: amount)
        is Quarterly -> amountPerQuarter * 4.0
        is SemiAnnual -> amountPerHalf * 2.0
        is CalendarYear -> amount
        is AnniversaryYear -> amount
        is MultiYear -> if (amortizeMultiYear) annualizedAmount else amount
        Ongoing -> 0.0
    }

    /**
     * Short human-readable cadence badge label for UI display.
     */
    fun shortLabel(): String = when (this) {
        is Monthly -> "Monthly"
        is Quarterly -> "Quarterly"
        is SemiAnnual -> "Semi-Annual"
        is CalendarYear -> "Calendar Year"
        is AnniversaryYear -> "Cardmember Year"
        is MultiYear -> "Every $cycleYears Years"
        Ongoing -> "Ongoing Perk"
    }
}
