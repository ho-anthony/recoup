package com.recoup.app

import com.recoup.app.data.catalog.Curated2026Catalog
import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.CardTemplate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Curated2026CatalogTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun catalogContainsAllTenVerified2026CardsWithUniqueIds() {
        assertEquals(202612, Curated2026Catalog.CATALOG_VERSION)
        val cards = Curated2026Catalog.cards
        assertEquals(10, cards.size)

        val expectedCardIds = setOf(
            "chase_sapphire_reserve",
            "amex_platinum_personal",
            "amex_gold",
            "capital_one_venture_x",
            "amex_business_platinum",
            "chase_sapphire_preferred",
            "amex_hilton_aspire",
            "amex_marriott_brilliant",
            "amex_delta_reserve",
            "amex_blue_cash_preferred",
        )
        assertEquals(expectedCardIds, cards.map { it.id }.toSet())

        val globalBenefitIds = mutableSetOf<String>()
        var totalCredits = 0
        var totalOngoingPerks = 0

        for (card in cards) {
            assertEquals(Curated2026Catalog.CATALOG_VERSION, card.catalogVersion)
            assertTrue(card.name.isNotBlank(), "Blank name for ${card.id}")
            assertTrue(card.issuer.isNotBlank(), "Blank issuer for ${card.id}")
            assertTrue(card.annualFee > 0.0, "Non-positive annual fee for ${card.id}")
            assertTrue(card.defaultAuFee >= 0.0, "Negative AU fee for ${card.id}")
            assertTrue(isValidHexColor(card.accentColorHex), "Invalid accent hex on ${card.id}: ${card.accentColorHex}")
            assertTrue(isValidHexColor(card.secondaryColorHex), "Invalid secondary hex on ${card.id}: ${card.secondaryColorHex}")

            val perCardBenefitIds = card.benefits.map { it.id }.toSet()
            assertEquals(card.benefits.size, perCardBenefitIds.size, "Duplicate benefit IDs inside ${card.id}")

            for (benefit in card.benefits) {
                assertTrue(globalBenefitIds.add(benefit.id), "Duplicate global benefit ID: ${benefit.id}")
                if (benefit.isNonDollarPerk) {
                    assertEquals(BenefitCadence.Ongoing, benefit.cadence, "Ongoing perk must use Ongoing cadence: ${benefit.id}")
                    totalOngoingPerks++
                } else {
                    assertTrue(benefit.cadence !is BenefitCadence.Ongoing, "Dollar credit cannot use Ongoing cadence: ${benefit.id}")
                    assertTrue(benefit.cadence.annualFaceValue() > 0.0, "Dollar credit must have positive value: ${benefit.id}")
                    totalCredits++
                }
            }
        }

        assertEquals(56, totalCredits)
        assertEquals(54, totalOngoingPerks)
        assertEquals(110, globalBenefitIds.size)
    }

    @Test
    fun everyBenefitHasRichLearnMoreContentAndValidHttpsUrls() {
        for (card in Curated2026Catalog.cards) {
            for (benefit in card.benefits) {
                assertTrue(benefit.title.isNotBlank(), "Blank title on ${benefit.id}")
                assertTrue(benefit.shortSummary.isNotBlank(), "Blank shortSummary on ${benefit.id}")
                assertTrue(
                    benefit.howToTriggerSteps.size in 2..4,
                    "Expected 2..4 howToTriggerSteps on ${benefit.id}, got ${benefit.howToTriggerSteps.size}",
                )
                assertTrue(
                    benefit.howToTriggerSteps.all { it.isNotBlank() },
                    "Blank trigger step on ${benefit.id}",
                )
                assertTrue(
                    benefit.qualifyingMerchants.isNotEmpty() && benefit.qualifyingMerchants.all { it.isNotBlank() },
                    "Missing qualifyingMerchants on ${benefit.id}",
                )
                assertTrue(
                    benefit.finePrintGotchas.size in 2..4,
                    "Expected 2..4 finePrintGotchas on ${benefit.id}, got ${benefit.finePrintGotchas.size}",
                )
                assertTrue(
                    benefit.finePrintGotchas.all { it.isNotBlank() },
                    "Blank gotcha on ${benefit.id}",
                )
                assertTrue(
                    benefit.officialTermsUrl.startsWith("https://"),
                    "officialTermsUrl must be https:// on ${benefit.id}, got ${benefit.officialTermsUrl}",
                )
                benefit.enrollmentUrl?.let { url ->
                    assertTrue(
                        url.startsWith("https://"),
                        "enrollmentUrl must be https:// on ${benefit.id}, got $url",
                    )
                }
            }
        }
    }

    @Test
    fun annualFeesAndKey2026CreditMathSpotChecks() {
        val csr = assertNotNull(Curated2026Catalog.findCard("chase_sapphire_reserve"))
        assertEquals(795.0, csr.annualFee)
        assertEquals(195.0, csr.defaultAuFee)
        val csrDoorDash = assertNotNull(csr.benefits.find { it.id == "csr_doordash_monthly" })
        assertEquals(420.0, csrDoorDash.cadence.annualFaceValue())
        val csrEdit = assertNotNull(csr.benefits.find { it.id == "csr_the_edit_hotel" })
        assertEquals(500.0, csrEdit.cadence.annualFaceValue())

        val plat = assertNotNull(Curated2026Catalog.findCard("amex_platinum_personal"))
        assertEquals(895.0, plat.annualFee)
        assertEquals(195.0, plat.defaultAuFee)
        val platUberCash = assertNotNull(plat.benefits.find { it.id == "amex_plat_uber_cash" })
        assertEquals(BenefitCadence.Monthly(amount = 15.0, decemberAmountOverride = 35.0), platUberCash.cadence)
        assertEquals(200.0, platUberCash.cadence.annualFaceValue())
        val platResy = assertNotNull(plat.benefits.find { it.id == "amex_plat_resy_credit" })
        assertEquals(400.0, platResy.cadence.annualFaceValue())
        val platLulu = assertNotNull(plat.benefits.find { it.id == "amex_plat_lululemon_credit" })
        assertEquals(300.0, platLulu.cadence.annualFaceValue())
        val platClear = assertNotNull(plat.benefits.find { it.id == "amex_plat_clear_credit" })
        assertEquals(219.0, platClear.cadence.annualFaceValue())
        assertFalse(
            plat.benefits.any { it.title.contains("Saks", ignoreCase = true) },
            "Retired Saks Fifth Avenue credit must not be listed as active in Dec 2026",
        )

        val gold = assertNotNull(Curated2026Catalog.findCard("amex_gold"))
        assertEquals(325.0, gold.annualFee)
        assertEquals(0.0, gold.defaultAuFee)
        val goldCreditSum = gold.benefits.filterNot { it.isNonDollarPerk }.sumOf { it.cadence.annualFaceValue() }
        assertEquals(424.0, goldCreditSum)

        val vx = assertNotNull(Curated2026Catalog.findCard("capital_one_venture_x"))
        assertEquals(395.0, vx.annualFee)
        assertEquals(0.0, vx.defaultAuFee)
        val vxTravel = assertNotNull(vx.benefits.find { it.id == "vx_travel_credit" })
        assertEquals(BenefitCadence.AnniversaryYear(300.0), vxTravel.cadence)

        val bizPlat = assertNotNull(Curated2026Catalog.findCard("amex_business_platinum"))
        assertEquals(895.0, bizPlat.annualFee)
        assertEquals(400.0, bizPlat.defaultAuFee)

        val csp = assertNotNull(Curated2026Catalog.findCard("chase_sapphire_preferred"))
        assertEquals(95.0, csp.annualFee)
        assertEquals(0.0, csp.defaultAuFee)
        val cspHotel = assertNotNull(csp.benefits.find { it.id == "csp_hotel_credit" })
        assertEquals(100.0, cspHotel.cadence.annualFaceValue())

        val aspire = assertNotNull(Curated2026Catalog.findCard("amex_hilton_aspire"))
        assertEquals(550.0, aspire.annualFee)
        assertEquals(0.0, aspire.defaultAuFee)

        val brilliant = assertNotNull(Curated2026Catalog.findCard("amex_marriott_brilliant"))
        assertEquals(650.0, brilliant.annualFee)
        assertEquals(0.0, brilliant.defaultAuFee)

        val deltaReserve = assertNotNull(Curated2026Catalog.findCard("amex_delta_reserve"))
        assertEquals(650.0, deltaReserve.annualFee)
        assertEquals(175.0, deltaReserve.defaultAuFee)

        val bcp = assertNotNull(Curated2026Catalog.findCard("amex_blue_cash_preferred"))
        assertEquals(95.0, bcp.annualFee)
        assertEquals(0.0, bcp.defaultAuFee)
        val bcpDisney = assertNotNull(bcp.benefits.find { it.id == "bcp_disney_streaming" })
        assertEquals(120.0, bcpDisney.cadence.annualFaceValue())
    }

    @Test
    fun findCardAndSearchWorkAcrossNamesIssuersAndMerchants() {
        assertNull(Curated2026Catalog.findCard("non_existent_card"))
        assertEquals(10, Curated2026Catalog.search("").size)
        assertEquals(10, Curated2026Catalog.search("   ").size)

        val chaseCards = Curated2026Catalog.search("Chase")
        assertEquals(setOf("chase_sapphire_reserve", "chase_sapphire_preferred"), chaseCards.map { it.id }.toSet())

        val luluCards = Curated2026Catalog.search("lululemon")
        assertEquals(listOf("amex_platinum_personal"), luluCards.map { it.id })

        val resyCards = Curated2026Catalog.search("Resy")
        assertEquals(
            setOf("amex_platinum_personal", "amex_gold", "amex_delta_reserve"),
            resyCards.map { it.id }.toSet(),
        )

        val amexPlatCards = Curated2026Catalog.search("Amex Plat")
        assertEquals(
            listOf("amex_platinum_personal", "amex_business_platinum"),
            amexPlatCards.take(2).map { it.id },
        )

        val stubHubCards = Curated2026Catalog.search("StubHub")
        assertEquals(listOf("chase_sapphire_reserve"), stubHubCards.map { it.id })
    }

    @Test
    fun entireCatalogRoundTripsThroughJsonSerialization() {
        val serializer = ListSerializer(CardTemplate.serializer())
        val encoded = json.encodeToString(serializer, Curated2026Catalog.cards)
        val decoded = json.decodeFromString(serializer, encoded)
        assertEquals(Curated2026Catalog.cards, decoded)
    }

    private fun isValidHexColor(hex: String): Boolean {
        if (hex.length != 7 || !hex.startsWith("#")) return false
        return hex.substring(1).all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }
}
