package com.recoup.app.domain.engine

import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.PeriodWindow
import com.recoup.app.domain.model.RecoupmentWindowMode
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Pure date and reset-cycle calculation engine for credit card benefits and recoupment windows.
 * Handles calendar boundaries, cardmember anniversary years (including Feb 29 leap years),
 * irregular monthly overrides (e.g., Amex Platinum December Uber Cash), and multi-year cycles.
 */
object ResetCycleEngine {

    private val MONTH_SHORT_NAMES = arrayOf(
        "", "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInMonth(year: Int, monthNumber: Int): Int = when (monthNumber) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 30
    }

    /**
     * Constructs a valid [LocalDate], safely clamping month to 1..12 and day to the last day of
     * that month (e.g., Feb 29 in a non-leap year becomes Feb 28).
     */
    fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate {
        val clampedMonth = month.coerceIn(1, 12)
        val maxDay = daysInMonth(year, clampedMonth)
        return LocalDate(year, clampedMonth, day.coerceIn(1, maxDay))
    }

    /**
     * Computes days remaining from [referenceDate] until [endDate] (0 if expiring today or past).
     */
    fun daysRemaining(referenceDate: LocalDate, endDate: LocalDate): Int =
        referenceDate.daysUntil(endDate).coerceAtLeast(0)

    /**
     * Computes the active recoupment window (Anniversary Year or Calendar Year) containing [referenceDate].
     */
    fun recoupmentWindow(
        windowMode: RecoupmentWindowMode,
        referenceDate: LocalDate,
        anniversaryMonth: Int,
        anniversaryDay: Int,
    ): PeriodWindow = when (windowMode) {
        RecoupmentWindowMode.ANNIVERSARY_YEAR -> {
            val (start, end) = anniversaryBounds(referenceDate, anniversaryMonth, anniversaryDay)
            PeriodWindow(
                periodKey = "ANN-$start",
                label = "Cardmember Year (${formatShortDate(start)} – ${formatShortDate(end)})",
                startDate = start,
                endDate = end,
                daysRemaining = daysRemaining(referenceDate, end),
                totalAllowance = 0.0,
            )
        }

        RecoupmentWindowMode.CALENDAR_YEAR -> {
            val start = LocalDate(referenceDate.year, 1, 1)
            val end = LocalDate(referenceDate.year, 12, 31)
            PeriodWindow(
                periodKey = "${referenceDate.year}",
                label = "${referenceDate.year} Calendar Year",
                startDate = start,
                endDate = end,
                daysRemaining = daysRemaining(referenceDate, end),
                totalAllowance = 0.0,
            )
        }
    }

    /**
     * Computes the active [PeriodWindow] for [cadence] containing [referenceDate].
     *
     * @param allowanceOverride Optional user override for the period face-value allowance.
     */
    fun currentPeriod(
        cadence: BenefitCadence,
        referenceDate: LocalDate,
        anniversaryMonth: Int,
        anniversaryDay: Int,
        allowanceOverride: Double? = null,
    ): PeriodWindow = when (cadence) {
        is BenefitCadence.Monthly -> monthlyPeriod(
            year = referenceDate.year,
            month = referenceDate.monthNumber,
            cadence = cadence,
            referenceDate = referenceDate,
            allowanceOverride = allowanceOverride,
        )

        is BenefitCadence.Quarterly -> {
            val quarter = ((referenceDate.monthNumber - 1) / 3) + 1
            quarterlyPeriod(
                year = referenceDate.year,
                quarter = quarter,
                cadence = cadence,
                referenceDate = referenceDate,
                allowanceOverride = allowanceOverride,
            )
        }

        is BenefitCadence.SemiAnnual -> {
            val half = if (referenceDate.monthNumber <= 6) 1 else 2
            semiAnnualPeriod(
                year = referenceDate.year,
                half = half,
                cadence = cadence,
                referenceDate = referenceDate,
                allowanceOverride = allowanceOverride,
            )
        }

        is BenefitCadence.CalendarYear -> calendarYearPeriod(
            year = referenceDate.year,
            cadence = cadence,
            referenceDate = referenceDate,
            allowanceOverride = allowanceOverride,
        )

        is BenefitCadence.AnniversaryYear -> {
            val (start, end) = anniversaryBounds(referenceDate, anniversaryMonth, anniversaryDay)
            anniversaryPeriod(
                start = start,
                end = end,
                cadence = cadence,
                referenceDate = referenceDate,
                allowanceOverride = allowanceOverride,
            )
        }

        is BenefitCadence.MultiYear -> {
            val cycleYears = cadence.cycleYears.coerceAtLeast(1)
            val start = LocalDate(referenceDate.year, 1, 1)
            val end = LocalDate(referenceDate.year + cycleYears - 1, 12, 31)
            PeriodWindow(
                periodKey = "MY-${referenceDate.year}",
                label = "${referenceDate.year}–${end.year} ($cycleYears-Yr Cycle)",
                startDate = start,
                endDate = end,
                daysRemaining = daysRemaining(referenceDate, end),
                totalAllowance = allowanceOverride ?: cadence.amount,
            )
        }

        BenefitCadence.Ongoing -> {
            val start = LocalDate(referenceDate.year, 1, 1)
            val end = LocalDate(referenceDate.year, 12, 31)
            PeriodWindow(
                periodKey = "ONGOING-${referenceDate.year}",
                label = "Ongoing Perk",
                startDate = start,
                endDate = end,
                daysRemaining = daysRemaining(referenceDate, end),
                totalAllowance = 0.0,
            )
        }
    }

    /**
     * Returns all [PeriodWindow]s of [cadence] that overlap `[windowStart, windowEnd]` inclusive,
     * ordered chronologically. This enables accurate recoupment aggregation when calendar-based
     * credits (Monthly, Quarterly, SemiAnnual, CalendarYear) span across an Anniversary Year
     * recoupment window, or vice versa.
     */
    fun periodsOverlappingWindow(
        cadence: BenefitCadence,
        windowStart: LocalDate,
        windowEnd: LocalDate,
        anniversaryMonth: Int,
        anniversaryDay: Int,
        referenceDate: LocalDate = windowEnd,
        allowanceOverride: Double? = null,
    ): List<PeriodWindow> {
        if (windowEnd < windowStart) return emptyList()

        return when (cadence) {
            is BenefitCadence.Monthly -> {
                val result = mutableListOf<PeriodWindow>()
                var year = windowStart.year
                var month = windowStart.monthNumber
                while (year < windowEnd.year || (year == windowEnd.year && month <= windowEnd.monthNumber)) {
                    result.add(
                        monthlyPeriod(year, month, cadence, referenceDate, allowanceOverride),
                    )
                    if (month == 12) {
                        month = 1
                        year += 1
                    } else {
                        month += 1
                    }
                }
                result
            }

            is BenefitCadence.Quarterly -> {
                val result = mutableListOf<PeriodWindow>()
                var year = windowStart.year
                var quarter = ((windowStart.monthNumber - 1) / 3) + 1
                val endQuarter = ((windowEnd.monthNumber - 1) / 3) + 1
                while (year < windowEnd.year || (year == windowEnd.year && quarter <= endQuarter)) {
                    result.add(
                        quarterlyPeriod(year, quarter, cadence, referenceDate, allowanceOverride),
                    )
                    if (quarter == 4) {
                        quarter = 1
                        year += 1
                    } else {
                        quarter += 1
                    }
                }
                result
            }

            is BenefitCadence.SemiAnnual -> {
                val result = mutableListOf<PeriodWindow>()
                var year = windowStart.year
                var half = if (windowStart.monthNumber <= 6) 1 else 2
                val endHalf = if (windowEnd.monthNumber <= 6) 1 else 2
                while (year < windowEnd.year || (year == windowEnd.year && half <= endHalf)) {
                    result.add(
                        semiAnnualPeriod(year, half, cadence, referenceDate, allowanceOverride),
                    )
                    if (half == 2) {
                        half = 1
                        year += 1
                    } else {
                        half += 1
                    }
                }
                result
            }

            is BenefitCadence.CalendarYear -> {
                (windowStart.year..windowEnd.year).map { year ->
                    calendarYearPeriod(year, cadence, referenceDate, allowanceOverride)
                }
            }

            is BenefitCadence.AnniversaryYear -> {
                val result = mutableListOf<PeriodWindow>()
                var (start, end) = anniversaryBounds(windowStart, anniversaryMonth, anniversaryDay)
                while (start <= windowEnd) {
                    if (end >= windowStart) {
                        result.add(
                            anniversaryPeriod(start, end, cadence, referenceDate, allowanceOverride),
                        )
                    }
                    val nextStart = safeLocalDate(start.year + 1, anniversaryMonth, anniversaryDay)
                    val nextFollowing = safeLocalDate(start.year + 2, anniversaryMonth, anniversaryDay)
                    start = nextStart
                    end = nextFollowing.minus(DatePeriod(days = 1))
                }
                result
            }

            is BenefitCadence.MultiYear -> {
                val cycleYears = cadence.cycleYears.coerceAtLeast(1)
                (windowStart.year..windowEnd.year).map { year ->
                    val start = LocalDate(year, 1, 1)
                    val end = LocalDate(year + cycleYears - 1, 12, 31)
                    PeriodWindow(
                        periodKey = "MY-$year",
                        label = "$year–${end.year} ($cycleYears-Yr Cycle)",
                        startDate = start,
                        endDate = end,
                        daysRemaining = daysRemaining(referenceDate, end),
                        totalAllowance = allowanceOverride ?: cadence.amount,
                    )
                }
            }

            BenefitCadence.Ongoing -> listOf(
                currentPeriod(cadence, referenceDate, anniversaryMonth, anniversaryDay, allowanceOverride),
            )
        }
    }

    /**
     * Computes `(startDate, endDate)` for the cardmember anniversary year containing [referenceDate].
     * Safely handles Feb 29 anniversaries in non-leap years.
     */
    fun anniversaryBounds(
        referenceDate: LocalDate,
        anniversaryMonth: Int,
        anniversaryDay: Int,
    ): Pair<LocalDate, LocalDate> {
        val thisYearAnniversary = safeLocalDate(referenceDate.year, anniversaryMonth, anniversaryDay)
        return if (referenceDate >= thisYearAnniversary) {
            val nextAnniversary = safeLocalDate(referenceDate.year + 1, anniversaryMonth, anniversaryDay)
            thisYearAnniversary to nextAnniversary.minus(DatePeriod(days = 1))
        } else {
            val prevAnniversary = safeLocalDate(referenceDate.year - 1, anniversaryMonth, anniversaryDay)
            prevAnniversary to thisYearAnniversary.minus(DatePeriod(days = 1))
        }
    }

    private fun monthlyPeriod(
        year: Int,
        month: Int,
        cadence: BenefitCadence.Monthly,
        referenceDate: LocalDate,
        allowanceOverride: Double?,
    ): PeriodWindow {
        val start = LocalDate(year, month, 1)
        val end = LocalDate(year, month, daysInMonth(year, month))
        val key = "$year-${month.toString().padStart(2, '0')}"
        return PeriodWindow(
            periodKey = key,
            label = "${monthShortName(month)} $year",
            startDate = start,
            endDate = end,
            daysRemaining = daysRemaining(referenceDate, end),
            totalAllowance = allowanceOverride ?: cadence.amountForMonth(month),
        )
    }

    private fun quarterlyPeriod(
        year: Int,
        quarter: Int,
        cadence: BenefitCadence.Quarterly,
        referenceDate: LocalDate,
        allowanceOverride: Double?,
    ): PeriodWindow {
        val startMonth = (quarter - 1) * 3 + 1
        val endMonth = startMonth + 2
        val start = LocalDate(year, startMonth, 1)
        val end = LocalDate(year, endMonth, daysInMonth(year, endMonth))
        return PeriodWindow(
            periodKey = "$year-Q$quarter",
            label = "Q$quarter $year",
            startDate = start,
            endDate = end,
            daysRemaining = daysRemaining(referenceDate, end),
            totalAllowance = allowanceOverride ?: cadence.amountPerQuarter,
        )
    }

    private fun semiAnnualPeriod(
        year: Int,
        half: Int,
        cadence: BenefitCadence.SemiAnnual,
        referenceDate: LocalDate,
        allowanceOverride: Double?,
    ): PeriodWindow {
        val startMonth = if (half == 1) 1 else 7
        val endMonth = if (half == 1) 6 else 12
        val start = LocalDate(year, startMonth, 1)
        val end = LocalDate(year, endMonth, daysInMonth(year, endMonth))
        val range = if (half == 1) "Jan–Jun" else "Jul–Dec"
        return PeriodWindow(
            periodKey = "$year-H$half",
            label = "H$half $year ($range)",
            startDate = start,
            endDate = end,
            daysRemaining = daysRemaining(referenceDate, end),
            totalAllowance = allowanceOverride ?: cadence.amountPerHalf,
        )
    }

    private fun calendarYearPeriod(
        year: Int,
        cadence: BenefitCadence.CalendarYear,
        referenceDate: LocalDate,
        allowanceOverride: Double?,
    ): PeriodWindow {
        val start = LocalDate(year, 1, 1)
        val end = LocalDate(year, 12, 31)
        return PeriodWindow(
            periodKey = "$year",
            label = "$year Calendar Year",
            startDate = start,
            endDate = end,
            daysRemaining = daysRemaining(referenceDate, end),
            totalAllowance = allowanceOverride ?: cadence.amount,
        )
    }

    private fun anniversaryPeriod(
        start: LocalDate,
        end: LocalDate,
        cadence: BenefitCadence.AnniversaryYear,
        referenceDate: LocalDate,
        allowanceOverride: Double?,
    ): PeriodWindow = PeriodWindow(
        periodKey = "ANN-$start",
        label = "${formatShortDate(start)} – ${formatShortDate(end)}",
        startDate = start,
        endDate = end,
        daysRemaining = daysRemaining(referenceDate, end),
        totalAllowance = allowanceOverride ?: cadence.amount,
    )

    private fun monthShortName(monthNumber: Int): String =
        MONTH_SHORT_NAMES[monthNumber.coerceIn(1, 12)]

    private fun formatShortDate(date: LocalDate): String =
        "${monthShortName(date.monthNumber)} ${date.dayOfMonth}, ${date.year}"
}
