package com.recoup.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class BenefitCategory(val displayName: String) {
    @SerialName("Travel")
    TRAVEL("Travel"),

    @SerialName("Dining")
    DINING("Dining"),

    @SerialName("Lifestyle")
    LIFESTYLE("Lifestyle"),

    @SerialName("Entertainment")
    ENTERTAINMENT("Entertainment"),

    @SerialName("Shopping")
    SHOPPING("Shopping"),

    @SerialName("Protection")
    PROTECTION("Protection"),

    @SerialName("Lounge")
    LOUNGE("Lounge"),

    @SerialName("Status")
    STATUS("Status"),

    @SerialName("Other")
    OTHER("Other"),
}

@Serializable
enum class CardFinish {
    @SerialName("PLATINUM")
    PLATINUM,

    @SerialName("GOLD")
    GOLD,

    @SerialName("ROSE_GOLD")
    ROSE_GOLD,

    @SerialName("SAPPHIRE")
    SAPPHIRE,

    @SerialName("OBSIDIAN")
    OBSIDIAN,

    @SerialName("TITANIUM")
    TITANIUM,

    @SerialName("COBALT")
    COBALT,

    @SerialName("EMERALD")
    EMERALD,

    @SerialName("CRIMSON")
    CRIMSON,

    @SerialName("PEARL")
    PEARL,
}

/**
 * Immutable catalog definition of a single credit card statement credit or ongoing perk.
 */
@Serializable
data class BenefitTemplate(
    val id: String,
    val title: String,
    val shortSummary: String,
    val category: BenefitCategory,
    val cadence: BenefitCadence,
    val isNonDollarPerk: Boolean = cadence is BenefitCadence.Ongoing,
    val enrollmentRequired: Boolean = false,
    val howToTriggerSteps: List<String> = emptyList(),
    val qualifyingMerchants: List<String> = emptyList(),
    val finePrintGotchas: List<String> = emptyList(),
    val officialTermsUrl: String = "",
    val enrollmentUrl: String? = null,
)

/**
 * Immutable catalog definition of a credit card product and its full benefits suite.
 */
@Serializable
data class CardTemplate(
    val id: String,
    val name: String,
    val issuer: String,
    val annualFee: Double,
    val defaultAuFee: Double = 0.0,
    val accentColorHex: String,
    val secondaryColorHex: String,
    val cardFinish: CardFinish = CardFinish.OBSIDIAN,
    val benefits: List<BenefitTemplate>,
    val catalogVersion: Int = 1,
)
