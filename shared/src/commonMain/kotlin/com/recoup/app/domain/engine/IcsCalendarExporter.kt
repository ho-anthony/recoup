package com.recoup.app.domain.engine

import com.recoup.app.domain.model.ExpiringSoonItem
import com.recoup.app.domain.model.PortfolioSummary
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.abs
import kotlin.math.round

/**
 * Generates RFC 5545 compliant `.ics` calendar files containing reminder `VEVENT`s
 * (with 3-day-prior `VALARM` notifications) for upcoming expiring unused credit card benefits.
 */
object IcsCalendarExporter {

    private const val CRLF = "\r\n"
    private const val DEFAULT_REMINDER_DAYS = 3

    /**
     * Exports reminders for a [PortfolioSummary].
     *
     * @param includeAllUnused If false (default), exports `summary.expiringSoonItems`;
     *                         if true, exports all unused/partially-used credits across all cards.
     */
    fun exportPortfolio(
        summary: PortfolioSummary,
        referenceDate: LocalDate,
        reminderDaysBefore: Int = DEFAULT_REMINDER_DAYS,
        includeAllUnused: Boolean = false,
    ): String {
        val items = if (includeAllUnused) {
            ExpiringSoonEngine.collectExpiringSoon(summary.cardScorecards, includeAllUnused = true)
        } else {
            summary.expiringSoonItems
        }
        return exportItems(
            items = items,
            referenceDate = referenceDate,
            reminderDaysBefore = reminderDaysBefore,
        )
    }

    /**
     * Generates an RFC 5545 `.ics` string for [items].
     */
    fun exportItems(
        items: List<ExpiringSoonItem>,
        referenceDate: LocalDate,
        reminderDaysBefore: Int = DEFAULT_REMINDER_DAYS,
    ): String {
        val safeReminderDays = reminderDaysBefore.coerceAtLeast(1)
        val lines = mutableListOf<String>()

        lines.add("BEGIN:VCALENDAR")
        lines.add("VERSION:2.0")
        lines.add("PRODID:-//Recoup//Credit Card Benefits Tracker//EN")
        lines.add("CALSCALE:GREGORIAN")
        lines.add("METHOD:PUBLISH")
        lines.add("X-WR-CALNAME:Recoup Credit Expirations")

        val dtStamp = "${formatIcsDate(referenceDate)}T000000Z"

        for (item in items) {
            val status = item.benefitStatus
            val benefit = status.benefit
            val period = status.currentPeriod
            val remaining = status.faceRemaining
            if (remaining <= 0.005) continue

            val remainingFormatted = formatCurrency(remaining)
            val uid = "recoup-${sanitizeUid(item.userCardId)}-${sanitizeUid(benefit.id)}-${sanitizeUid(period.periodKey)}@recoup.app"
            val dtStart = formatIcsDate(period.endDate)
            val dtEnd = formatIcsDate(period.endDate.plus(DatePeriod(days = 1)))

            val summaryText = "Use $remainingFormatted ${benefit.title} (${item.cardName})"
            val descriptionParts = buildList {
                add("Card: ${item.cardName} (${item.issuer})")
                add("Benefit: ${benefit.title}")
                add("Remaining Allowance: $remainingFormatted of ${formatCurrency(status.faceAllowance)}")
                add("Period: ${period.label} (Expires ${period.endDate})")
                if (benefit.enrollmentRequired && !status.isEnrolled) {
                    add("Action Required: Enrollment required before purchase.")
                }
                if (benefit.shortSummary.isNotBlank()) {
                    add("Details: ${benefit.shortSummary}")
                }
                val url = benefit.enrollmentUrl?.takeIf { it.isNotBlank() } ?: benefit.officialTermsUrl
                if (url.isNotBlank()) {
                    add("Terms/Enrollment: $url")
                }
            }.joinToString("\n")

            val alarmDescription = "Reminder: $remainingFormatted ${benefit.title} on ${item.cardName} expires in $safeReminderDays days"

            lines.add("BEGIN:VEVENT")
            lines.add(foldLine("UID:$uid"))
            lines.add("DTSTAMP:$dtStamp")
            lines.add("DTSTART;VALUE=DATE:$dtStart")
            lines.add("DTEND;VALUE=DATE:$dtEnd")
            lines.add(foldLine("SUMMARY:${escapeText(summaryText)}"))
            lines.add(foldLine("DESCRIPTION:${escapeText(descriptionParts)}"))
            lines.add("BEGIN:VALARM")
            lines.add("ACTION:DISPLAY")
            lines.add("TRIGGER:-P${safeReminderDays}D")
            lines.add(foldLine("DESCRIPTION:${escapeText(alarmDescription)}"))
            lines.add("END:VALARM")
            lines.add("END:VEVENT")
        }

        lines.add("END:VCALENDAR")
        return lines.joinToString(CRLF) + CRLF
    }

    internal fun formatIcsDate(date: LocalDate): String =
        buildString(8) {
            append(date.year.toString().padStart(4, '0'))
            append(date.monthNumber.toString().padStart(2, '0'))
            append(date.dayOfMonth.toString().padStart(2, '0'))
        }

    internal fun escapeText(text: String): String =
        text
            .replace("\\", "\\\\")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .replace(";", "\\;")
            .replace(",", "\\,")

    internal fun sanitizeUid(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9._-]"), "-")

    /**
     * Folds content lines exceeding 75 characters per RFC 5545 Section 3.1.
     */
    internal fun foldLine(line: String, maxLen: Int = 75): String {
        if (line.length <= maxLen) return line
        val sb = StringBuilder()
        var index = 0
        var limit = maxLen
        while (index < line.length) {
            val end = (index + limit).coerceAtMost(line.length)
            if (index > 0) {
                sb.append(CRLF)
                sb.append(' ')
            }
            sb.append(line.substring(index, end))
            index = end
            limit = maxLen - 1 // account for leading single space
        }
        return sb.toString()
    }

    private fun formatCurrency(amount: Double): String {
        val cents = round(abs(amount) * 100.0).toLong()
        val whole = cents / 100
        val frac = cents % 100
        return if (frac == 0L) {
            "$$whole"
        } else {
            "$$whole.${frac.toString().padStart(2, '0')}"
        }
    }
}
