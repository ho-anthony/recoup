package com.recoup.app.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents a household member / player profile (e.g., "Me (P1)", "Partner (P2)").
 */
@Serializable
data class CardholderProfile(
    val id: String,
    val name: String,
    val isDefault: Boolean = false,
)

/**
 * Per-benefit user customizations: face-value override, personal "true value" estimate,
 * enrollment tracking, visibility, and notes.
 */
@Serializable
data class BenefitOverride(
    val customFaceValue: Double? = null,
    val personalValuationOverride: Double? = null,
    val personalNotes: String = "",
    val isEnrolled: Boolean = false,
    val isHidden: Boolean = false,
)

/**
 * A credit card tracked in the user's portfolio.
 */
@Serializable
data class UserCard(
    val id: String,
    val templateId: String? = null,
    val customName: String,
    val issuer: String,
    val cardholderId: String,
    val baseAnnualFee: Double,
    val authorizedUserFee: Double = 0.0,
    val retentionOfferCredit: Double = 0.0,
    val anniversaryMonth: Int,
    val anniversaryDay: Int,
    val accentColorHex: String = "#1E293B",
    val secondaryColorHex: String = "#0F172A",
    val cardFinish: CardFinish = CardFinish.OBSIDIAN,
    val hiddenBenefitIds: Set<String> = emptySet(),
    val customBenefits: List<BenefitTemplate> = emptyList(),
    val benefitOverrides: Map<String, BenefitOverride> = emptyMap(),
    val addedAtEpochMs: Long = 0L,
)

/**
 * A logged redemption of a benefit within a specific reset period.
 */
@Serializable
data class RedemptionRecord(
    val id: String,
    val userCardId: String,
    val benefitId: String,
    val periodKey: String,
    val amountUsed: Double,
    val usedAtIsoDate: String,
    val note: String = "",
)

@Serializable
enum class RecoupmentWindowMode {
    ANNIVERSARY_YEAR,
    CALENDAR_YEAR,
}

@Serializable
enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

/**
 * Global portfolio calculation and display preferences.
 */
@Serializable
data class RecoupmentSettings(
    val windowMode: RecoupmentWindowMode = RecoupmentWindowMode.ANNIVERSARY_YEAR,
    val amortizeMultiYearCredits: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
)

/**
 * Complete serializable portfolio state for local persistence and cloud sync.
 */
@Serializable
data class PortfolioSnapshot(
    val cardholders: List<CardholderProfile> = emptyList(),
    val cards: List<UserCard> = emptyList(),
    val redemptions: List<RedemptionRecord> = emptyList(),
    val settings: RecoupmentSettings = RecoupmentSettings(),
    val updatedAtEpochMs: Long = 0L,
)
