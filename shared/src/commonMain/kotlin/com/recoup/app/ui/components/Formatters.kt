package com.recoup.app.ui.components

import androidx.compose.ui.graphics.Color
import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.math.roundToLong

private val SHORT_MONTHS = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

/**
 * Formats a dollar amount using pure Kotlin (multiplatform safe across Android, iOS, and JS).
 * Examples:
 * - `formatCurrency(695.0)` -> `"$695"`
 * - `formatCurrency(1250.5, showCents = true)` -> `"$1,250.50"`
 * - `formatCurrency(-45.0)` -> `"-$45"`
 */
fun formatCurrency(amount: Double, showCents: Boolean = false): String {
    if (amount.isNaN() || amount.isInfinite()) return if (showCents) "$0.00" else "$0"
    val normalized = if (abs(amount) < 0.005) 0.0 else amount
    val isNegative = normalized < 0.0
    val absValue = abs(normalized)
    val prefix = if (isNegative) "-$" else "$"

    return if (showCents) {
        val totalCents = (absValue * 100.0).roundToLong()
        val dollars = totalCents / 100L
        val cents = (totalCents % 100L).toInt()
        val centsStr = if (cents < 10) "0$cents" else "$cents"
        "$prefix${formatWithCommas(dollars)}.$centsStr"
    } else {
        val roundedDollars = absValue.roundToLong()
        val finalPrefix = if (isNegative && roundedDollars > 0L) "-$" else "$"
        "$finalPrefix${formatWithCommas(roundedDollars)}"
    }
}

/**
 * Formats a dollar amount with an explicit `+` / `-` sign (e.g., `+$120`, `-$45`, `$0`).
 */
fun formatSignedCurrency(amount: Double, showCents: Boolean = false): String {
    if (amount.isNaN() || amount.isInfinite()) return if (showCents) "$0.00" else "$0"
    val threshold = if (showCents) 0.005 else 0.5
    if (abs(amount) < threshold) return if (showCents) "$0.00" else "$0"
    val formatted = formatCurrency(abs(amount), showCents = showCents)
    return if (amount > 0.0) "+$formatted" else "-$formatted"
}

/**
 * Formats a decimal ratio as a whole-number percentage (e.g., `0.85` -> `"85%"`, `1.24` -> `"124%"`).
 */
fun formatPercent(ratio: Double, includeSign: Boolean = false): String {
    if (ratio.isNaN() || ratio.isInfinite()) return "0%"
    val pct = (ratio * 100.0).roundToLong()
    return when {
        includeSign && pct > 0L -> "+$pct%"
        else -> "$pct%"
    }
}

/**
 * Float overload of [formatPercent].
 */
fun formatPercent(ratio: Float, includeSign: Boolean = false): String =
    formatPercent(ratio.toDouble(), includeSign = includeSign)

/**
 * Formats a [LocalDate] as `"Dec 31, 2026"` using pure Kotlin.
 */
fun formatShortDate(date: LocalDate): String {
    val monthLabel = SHORT_MONTHS.getOrElse(date.monthNumber - 1) { "Jan" }
    return "$monthLabel ${date.dayOfMonth}, ${date.year}"
}

/**
 * Formats a [LocalDate] as `"Dec 31"` using pure Kotlin.
 */
fun formatMonthDay(date: LocalDate): String {
    val monthLabel = SHORT_MONTHS.getOrElse(date.monthNumber - 1) { "Jan" }
    return "$monthLabel ${date.dayOfMonth}"
}

/**
 * Formats a card anniversary month/day (1-based) as `"Mar 15"`.
 */
fun formatAnniversaryDate(month: Int, day: Int): String {
    val safeMonth = month.coerceIn(1, 12)
    val safeDay = day.coerceIn(1, 31)
    return "${SHORT_MONTHS[safeMonth - 1]} $safeDay"
}

/**
 * Formats remaining days in a reset window into a concise countdown label.
 */
fun formatDaysRemaining(daysRemaining: Int): String = when {
    daysRemaining <= 0 -> "Today"
    daysRemaining == 1 -> "1d left"
    else -> "${daysRemaining}d left"
}

/**
 * Parses a hex color string (`#RRGGBB`, `RRGGBB`, `#AARRGGBB`, `AARRGGBB`) into a Compose [Color].
 * Falls back to [fallback] if the string is blank or malformed.
 */
fun parseHexColor(
    hex: String,
    fallback: Color = Color(0xFF1E293B),
): Color {
    val cleaned = hex.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
    val parsed = when (cleaned.length) {
        6 -> cleaned.toLongOrNull(16)?.or(0xFF000000L)
        8 -> cleaned.toLongOrNull(16)
        else -> null
    } ?: return fallback
    return Color(parsed)
}

/**
 * Estimates perceived luminance (0f = black, 1f = white) for choosing high-contrast foreground text
 * on dynamic metallic credit card finishes.
 */
internal fun perceivedLuminance(color: Color): Float =
    (0.299f * color.red) + (0.587f * color.green) + (0.114f * color.blue)

/**
 * Linearly blends two colors by [fraction] in `[0f, 1f]`.
 */
internal fun blendColors(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t,
    )
}

private fun formatWithCommas(value: Long): String {
    val digits = value.toString()
    if (digits.length <= 3) return digits
    val sb = StringBuilder(digits.length + digits.length / 3)
    val firstGroup = digits.length % 3
    if (firstGroup > 0) {
        sb.append(digits, 0, firstGroup)
        if (digits.length > firstGroup) sb.append(',')
    }
    var i = firstGroup
    while (i < digits.length) {
        sb.append(digits, i, i + 3)
        i += 3
        if (i < digits.length) sb.append(',')
    }
    return sb.toString()
}
