package com.recoup.app

import com.recoup.app.domain.model.AuthState
import com.recoup.app.domain.model.AuthUser
import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.BenefitCategory
import com.recoup.app.domain.model.BenefitOverride
import com.recoup.app.domain.model.BenefitStatus
import com.recoup.app.domain.model.BenefitTemplate
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.CardScorecard
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.CardholderProfile
import com.recoup.app.domain.model.ExpiringSoonItem
import com.recoup.app.domain.model.PeriodWindow
import com.recoup.app.domain.model.PortfolioSnapshot
import com.recoup.app.domain.model.PortfolioSummary
import com.recoup.app.domain.model.RecoupmentSettings
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.domain.model.RedemptionRecord
import com.recoup.app.domain.model.ThemeMode
import com.recoup.app.domain.model.UserCard
import com.recoup.app.platform.InMemoryLocalStore
import com.recoup.app.platform.currentLocalDate
import com.recoup.app.platform.currentTimeMillis
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DomainModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun benefitCadenceAnnualFaceValueAndSerialization() {
        val uberCash = BenefitCadence.Monthly(amount = 15.0, decemberAmountOverride = 35.0)
        assertEquals(15.0, uberCash.amountForMonth(6))
        assertEquals(35.0, uberCash.amountForMonth(12))
        assertEquals(200.0, uberCash.annualFaceValue())

        val globalEntry = BenefitCadence.MultiYear(amount = 120.0, cycleYears = 4)
        assertEquals(30.0, globalEntry.annualFaceValue(amortizeMultiYear = true))
        assertEquals(120.0, globalEntry.annualFaceValue(amortizeMultiYear = false))

        val encoded = json.encodeToString(BenefitCadence.serializer(), uberCash)
        val decoded = json.decodeFromString(BenefitCadence.serializer(), encoded)
        assertEquals(uberCash, decoded)
    }

    @Test
    fun portfolioSnapshotRoundTripsThroughJson() {
        val benefit = BenefitTemplate(
            id = "uber-cash",
            title = "Uber Cash",
            shortSummary = "$15/mo + $20 bonus in Dec",
            category = BenefitCategory.TRAVEL,
            cadence = BenefitCadence.Monthly(amount = 15.0, decemberAmountOverride = 35.0),
            enrollmentRequired = true,
            howToTriggerSteps = listOf("Add card to Uber wallet"),
            qualifyingMerchants = listOf("Uber", "Uber Eats"),
            finePrintGotchas = listOf("Unused credits expire monthly"),
            officialTermsUrl = "https://www.americanexpress.com",
            enrollmentUrl = "https://global.americanexpress.com/card-benefits",
        )
        val template = CardTemplate(
            id = "amex-platinum",
            name = "American Express Platinum",
            issuer = "American Express",
            annualFee = 895.0,
            defaultAuFee = 195.0,
            accentColorHex = "#E2E8F0",
            secondaryColorHex = "#94A3B8",
            cardFinish = CardFinish.PLATINUM,
            benefits = listOf(benefit),
            catalogVersion = 2026,
        )
        assertEquals(template, json.decodeFromString(CardTemplate.serializer(), json.encodeToString(CardTemplate.serializer(), template)))

        val snapshot = PortfolioSnapshot(
            cardholders = listOf(CardholderProfile(id = "p1", name = "Me", isDefault = true)),
            cards = listOf(
                UserCard(
                    id = "card-1",
                    templateId = template.id,
                    customName = "My Platinum",
                    issuer = "American Express",
                    cardholderId = "p1",
                    baseAnnualFee = 895.0,
                    authorizedUserFee = 0.0,
                    retentionOfferCredit = 150.0,
                    anniversaryMonth = 3,
                    anniversaryDay = 15,
                    benefitOverrides = mapOf(
                        "uber-cash" to BenefitOverride(
                            personalValuationOverride = 160.0,
                            personalNotes = "Use for Uber Eats pickup",
                            isEnrolled = true,
                        ),
                    ),
                    addedAtEpochMs = 1_700_000_000_000L,
                ),
            ),
            redemptions = listOf(
                RedemptionRecord(
                    id = "red-1",
                    userCardId = "card-1",
                    benefitId = "uber-cash",
                    periodKey = "2026-12",
                    amountUsed = 35.0,
                    usedAtIsoDate = "2026-12-05",
                    note = "Airport ride",
                ),
            ),
            settings = RecoupmentSettings(
                windowMode = RecoupmentWindowMode.ANNIVERSARY_YEAR,
                amortizeMultiYearCredits = true,
                themeMode = ThemeMode.DARK,
            ),
            updatedAtEpochMs = 1_700_000_000_123L,
        )

        val serialized = json.encodeToString(PortfolioSnapshot.serializer(), snapshot)
        val restored = json.decodeFromString(PortfolioSnapshot.serializer(), serialized)
        assertEquals(snapshot, restored)
    }

    @Test
    fun scorecardAndAuthModelsSerializeCleanly() {
        val benefit = BenefitTemplate(
            id = "travel-credit",
            title = "Annual Travel Credit",
            shortSummary = "$300 automatic travel credit",
            category = BenefitCategory.TRAVEL,
            cadence = BenefitCadence.AnniversaryYear(300.0),
        )
        val window = PeriodWindow(
            periodKey = "ANN-2026-01-01",
            label = "2026 Cardmember Year",
            startDate = LocalDate(2026, 1, 1),
            endDate = LocalDate(2026, 12, 31),
            daysRemaining = 3,
            totalAllowance = 300.0,
        )
        val status = BenefitStatus(
            benefit = benefit,
            currentPeriod = window,
            faceAllowance = 300.0,
            faceUsed = 150.0,
            trueValueMax = 300.0,
            trueValueUsed = 150.0,
            isEnrolled = true,
            isFullyUsed = false,
            isExpiringSoon = true,
            daysRemaining = 3,
        )
        assertEquals(150.0, status.faceRemaining)
        assertEquals(0.5f, status.progressFraction)

        val userCard = UserCard(
            id = "csr-1",
            customName = "Sapphire Reserve",
            issuer = "Chase",
            cardholderId = "p1",
            baseAnnualFee = 795.0,
            anniversaryMonth = 1,
            anniversaryDay = 1,
        )
        val scorecard = CardScorecard(
            userCard = userCard,
            effectiveAnnualFee = 795.0,
            faceValueRecouped = 150.0,
            trueValueRecouped = 150.0,
            totalAvailableFaceValue = 300.0,
            netEffectiveFeeFace = 645.0,
            netEffectiveFeeTrue = 645.0,
            windowLabel = "2026 Cardmember Year",
            creditStatuses = listOf(status),
            ongoingPerkStatuses = emptyList(),
        )
        val summary = PortfolioSummary(
            totalEffectiveAnnualFees = 795.0,
            totalFaceRecouped = 150.0,
            totalTrueRecouped = 150.0,
            netFeeFace = 645.0,
            netFeeTrue = 645.0,
            cardScorecards = listOf(scorecard),
            expiringSoonItems = listOf(
                ExpiringSoonItem(
                    userCardId = userCard.id,
                    cardName = userCard.customName,
                    issuer = userCard.issuer,
                    accentColorHex = userCard.accentColorHex,
                    benefitStatus = status,
                ),
            ),
        )
        val decodedSummary = json.decodeFromString(
            PortfolioSummary.serializer(),
            json.encodeToString(PortfolioSummary.serializer(), summary),
        )
        assertEquals(summary, decodedSummary)

        val authState: AuthState = AuthState.Authenticated(
            AuthUser(uid = "uid-1", email = "user@example.com", displayName = "Test", isGuest = false),
        )
        assertEquals("uid-1", authState.currentUser?.uid)
        assertEquals(authState, json.decodeFromString(AuthState.serializer(), json.encodeToString(AuthState.serializer(), authState)))
    }

    @Test
    fun platformExpectsAndInMemoryStoreWork() {
        val store = InMemoryLocalStore()
        assertNull(store.getString("missing"))
        store.putString("k1", "v1")
        assertEquals("v1", store.getString("k1"))
        assertEquals(setOf("k1"), store.keys())
        store.remove("k1")
        assertNull(store.getString("k1"))

        assertTrue(currentLocalDate().year >= 2024)
        assertTrue(currentTimeMillis() > 0L)
    }
}
