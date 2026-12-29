package com.recoup.app

import com.recoup.app.domain.engine.ExpiringSoonEngine
import com.recoup.app.domain.engine.IcsCalendarExporter
import com.recoup.app.domain.engine.RecoupmentCalculator
import com.recoup.app.domain.engine.ResetCycleEngine
import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.BenefitCategory
import com.recoup.app.domain.model.BenefitOverride
import com.recoup.app.domain.model.BenefitTemplate
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.RecoupmentSettings
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.domain.model.RedemptionRecord
import com.recoup.app.domain.model.UserCard
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecoupmentEngineTest {

    // -------------------------------------------------------------------------
    // 1. ResetCycleEngine — All Cadences & Edge Cases
    // -------------------------------------------------------------------------

    @Test
    fun monthlyCadenceHandlesRegularAndDecemberOverride() {
        val uberCash = BenefitCadence.Monthly(amount = 15.0, decemberAmountOverride = 35.0)

        val nov = ResetCycleEngine.currentPeriod(
            cadence = uberCash,
            referenceDate = LocalDate(2026, 11, 20),
            anniversaryMonth = 3,
            anniversaryDay = 15,
        )
        assertEquals("2026-11", nov.periodKey)
        assertEquals("Nov 2026", nov.label)
        assertEquals(LocalDate(2026, 11, 1), nov.startDate)
        assertEquals(LocalDate(2026, 11, 30), nov.endDate)
        assertEquals(10, nov.daysRemaining)
        assertEquals(15.0, nov.totalAllowance)

        val dec = ResetCycleEngine.currentPeriod(
            cadence = uberCash,
            referenceDate = LocalDate(2026, 12, 28),
            anniversaryMonth = 3,
            anniversaryDay = 15,
        )
        assertEquals("2026-12", dec.periodKey)
        assertEquals("Dec 2026", dec.label)
        assertEquals(LocalDate(2026, 12, 1), dec.startDate)
        assertEquals(LocalDate(2026, 12, 31), dec.endDate)
        assertEquals(3, dec.daysRemaining)
        assertEquals(35.0, dec.totalAllowance)
    }

    @Test
    fun monthlyCadenceWithTwentyDollarDecemberOverride() {
        val credit = BenefitCadence.Monthly(amount = 15.0, decemberAmountOverride = 20.0)
        val dec = ResetCycleEngine.currentPeriod(
            cadence = credit,
            referenceDate = LocalDate(2026, 12, 10),
            anniversaryMonth = 1,
            anniversaryDay = 1,
        )
        assertEquals("2026-12", dec.periodKey)
        assertEquals(20.0, dec.totalAllowance)
    }

    @Test
    fun quarterlyCadenceComputesAllFourQuarters() {
        val quarterly = BenefitCadence.Quarterly(amountPerQuarter = 100.0)

        val q1 = ResetCycleEngine.currentPeriod(quarterly, LocalDate(2026, 2, 14), 1, 1)
        assertEquals("2026-Q1", q1.periodKey)
        assertEquals(LocalDate(2026, 1, 1), q1.startDate)
        assertEquals(LocalDate(2026, 3, 31), q1.endDate)
        assertEquals(100.0, q1.totalAllowance)

        val q2 = ResetCycleEngine.currentPeriod(quarterly, LocalDate(2026, 5, 1), 1, 1)
        assertEquals("2026-Q2", q2.periodKey)
        assertEquals(LocalDate(2026, 4, 1), q2.startDate)
        assertEquals(LocalDate(2026, 6, 30), q2.endDate)

        val q3 = ResetCycleEngine.currentPeriod(quarterly, LocalDate(2026, 8, 15), 1, 1)
        assertEquals("2026-Q3", q3.periodKey)
        assertEquals(LocalDate(2026, 7, 1), q3.startDate)
        assertEquals(LocalDate(2026, 9, 30), q3.endDate)

        val q4 = ResetCycleEngine.currentPeriod(quarterly, LocalDate(2026, 12, 28), 1, 1)
        assertEquals("2026-Q4", q4.periodKey)
        assertEquals(LocalDate(2026, 10, 1), q4.startDate)
        assertEquals(LocalDate(2026, 12, 31), q4.endDate)
        assertEquals(3, q4.daysRemaining)
    }

    @Test
    fun semiAnnualCadenceComputesH1AndH2ForStubHubOrSaks() {
        val semiAnnual = BenefitCadence.SemiAnnual(amountPerHalf = 150.0)

        val h1 = ResetCycleEngine.currentPeriod(semiAnnual, LocalDate(2026, 6, 10), 1, 1)
        assertEquals("2026-H1", h1.periodKey)
        assertEquals(LocalDate(2026, 1, 1), h1.startDate)
        assertEquals(LocalDate(2026, 6, 30), h1.endDate)
        assertEquals(20, h1.daysRemaining)
        assertEquals(150.0, h1.totalAllowance)

        val h2 = ResetCycleEngine.currentPeriod(semiAnnual, LocalDate(2026, 12, 28), 1, 1)
        assertEquals("2026-H2", h2.periodKey)
        assertEquals(LocalDate(2026, 7, 1), h2.startDate)
        assertEquals(LocalDate(2026, 12, 31), h2.endDate)
        assertEquals(3, h2.daysRemaining)
        assertEquals(150.0, h2.totalAllowance)
    }

    @Test
    fun calendarYearAndOngoingCadences() {
        val cal = ResetCycleEngine.currentPeriod(
            cadence = BenefitCadence.CalendarYear(200.0),
            referenceDate = LocalDate(2026, 12, 1),
            anniversaryMonth = 5,
            anniversaryDay = 10,
        )
        assertEquals("2026", cal.periodKey)
        assertEquals(LocalDate(2026, 1, 1), cal.startDate)
        assertEquals(LocalDate(2026, 12, 31), cal.endDate)
        assertEquals(30, cal.daysRemaining)
        assertEquals(200.0, cal.totalAllowance)

        val ongoing = ResetCycleEngine.currentPeriod(
            cadence = BenefitCadence.Ongoing,
            referenceDate = LocalDate(2026, 12, 28),
            anniversaryMonth = 5,
            anniversaryDay = 10,
        )
        assertEquals("ONGOING-2026", ongoing.periodKey)
        assertEquals(0.0, ongoing.totalAllowance)
    }

    @Test
    fun anniversaryYearHandlesLeapYearFeb29Safely() {
        val ann = BenefitCadence.AnniversaryYear(300.0)

        // On leap day itself (2024-02-29): starts 2024-02-29, ends 2025-02-27 (day before 2025-02-28)
        val onLeapDay = ResetCycleEngine.currentPeriod(ann, LocalDate(2024, 2, 29), 2, 29)
        assertEquals("ANN-2024-02-29", onLeapDay.periodKey)
        assertEquals(LocalDate(2024, 2, 29), onLeapDay.startDate)
        assertEquals(LocalDate(2025, 2, 27), onLeapDay.endDate)

        // Last day before non-leap anniversary (2025-02-27): still in 2024-02-29..2025-02-27
        val dayBefore = ResetCycleEngine.currentPeriod(ann, LocalDate(2025, 2, 27), 2, 29)
        assertEquals("ANN-2024-02-29", dayBefore.periodKey)
        assertEquals(0, dayBefore.daysRemaining)

        // Non-leap anniversary day (2025-02-28): rolls over cleanly to 2025-02-28..2026-02-27
        val rolledOver = ResetCycleEngine.currentPeriod(ann, LocalDate(2025, 2, 28), 2, 29)
        assertEquals("ANN-2025-02-28", rolledOver.periodKey)
        assertEquals(LocalDate(2025, 2, 28), rolledOver.startDate)
        assertEquals(LocalDate(2026, 2, 27), rolledOver.endDate)

        // Entering next leap year (2028-02-28): still in 2027-02-28..2028-02-28 (day before 2028-02-29)
        val preNextLeap = ResetCycleEngine.currentPeriod(ann, LocalDate(2028, 2, 28), 2, 29)
        assertEquals("ANN-2027-02-28", preNextLeap.periodKey)
        assertEquals(LocalDate(2028, 2, 28), preNextLeap.endDate)
        assertEquals(0, preNextLeap.daysRemaining)
    }

    @Test
    fun periodsOverlappingWindowHandlesAnniversaryToCalendarCrossover() {
        // Cardmember year: 2026-03-15 .. 2027-03-14
        val start = LocalDate(2026, 3, 15)
        val end = LocalDate(2027, 3, 14)

        val semiAnnuals = ResetCycleEngine.periodsOverlappingWindow(
            cadence = BenefitCadence.SemiAnnual(150.0),
            windowStart = start,
            windowEnd = end,
            anniversaryMonth = 3,
            anniversaryDay = 15,
        )
        assertEquals(listOf("2026-H1", "2026-H2", "2027-H1"), semiAnnuals.map { it.periodKey })

        val calYears = ResetCycleEngine.periodsOverlappingWindow(
            cadence = BenefitCadence.CalendarYear(200.0),
            windowStart = start,
            windowEnd = end,
            anniversaryMonth = 3,
            anniversaryDay = 15,
        )
        assertEquals(listOf("2026", "2027"), calYears.map { it.periodKey })
    }

    // -------------------------------------------------------------------------
    // 2. RecoupmentCalculator — Anniversary vs Calendar Window Crossover
    // -------------------------------------------------------------------------

    @Test
    fun anniversaryVsCalendarWindowModeFiltersRedemptionsAccurately() {
        val stubHub = BenefitTemplate(
            id = "stubhub",
            title = "StubHub Credit",
            shortSummary = "$150 H1 + $150 H2",
            category = BenefitCategory.ENTERTAINMENT,
            cadence = BenefitCadence.SemiAnnual(150.0),
        )
        val template = CardTemplate(
            id = "csr",
            name = "Chase Sapphire Reserve",
            issuer = "Chase",
            annualFee = 795.0,
            accentColorHex = "#1E3A8A",
            secondaryColorHex = "#0F172A",
            cardFinish = CardFinish.SAPPHIRE,
            benefits = listOf(stubHub),
        )
        // Anniversary is July 1 -> current cardmember year on 2026-12-28 is 2026-07-01..2027-06-30
        val card = UserCard(
            id = "card-csr",
            templateId = "csr",
            customName = "My CSR",
            issuer = "Chase",
            cardholderId = "p1",
            baseAnnualFee = 795.0,
            anniversaryMonth = 7,
            anniversaryDay = 1,
        )
        val redemptions = listOf(
            // Redeemed in H1 2026 (Feb 10) -> inside 2026 Calendar Year, OUTSIDE 2026-07-01..2027-06-30 Anniversary Year!
            RedemptionRecord("r1", "card-csr", "stubhub", "2026-H1", 150.0, "2026-02-10"),
            // Redeemed in H2 2026 (Nov 15) -> inside BOTH windows!
            RedemptionRecord("r2", "card-csr", "stubhub", "2026-H2", 100.0, "2026-11-15"),
        )
        val refDate = LocalDate(2026, 12, 28)

        val annScorecard = RecoupmentCalculator.calculateCardScorecard(
            userCard = card,
            template = template,
            cardRedemptions = redemptions,
            settings = RecoupmentSettings(windowMode = RecoupmentWindowMode.ANNIVERSARY_YEAR),
            referenceDate = refDate,
        )
        assertEquals(100.0, annScorecard.faceValueRecouped)
        assertEquals(695.0, annScorecard.netEffectiveFeeFace)

        val calScorecard = RecoupmentCalculator.calculateCardScorecard(
            userCard = card,
            template = template,
            cardRedemptions = redemptions,
            settings = RecoupmentSettings(windowMode = RecoupmentWindowMode.CALENDAR_YEAR),
            referenceDate = refDate,
        )
        assertEquals(250.0, calScorecard.faceValueRecouped)
        assertEquals(545.0, calScorecard.netEffectiveFeeFace)
        // Past redemptions attached sorted newest first
        assertEquals(listOf("r2", "r1"), calScorecard.creditStatuses.single().pastRedemptions.map { it.id })
    }

    // -------------------------------------------------------------------------
    // 3. Dual Valuation: Proportional Credits + Ongoing Perk Valuation
    // -------------------------------------------------------------------------

    @Test
    fun dualValuationScalesPartiallyUsedCreditsAndCountsOngoingPerks() {
        val hotelCredit = BenefitTemplate(
            id = "hotel",
            title = "Hotel Credit",
            shortSummary = "$300 Semi-Annual",
            category = BenefitCategory.TRAVEL,
            cadence = BenefitCadence.SemiAnnual(300.0),
        )
        val loungePerk = BenefitTemplate(
            id = "lounge",
            title = "Centurion Lounge",
            shortSummary = "Unlimited lounge access",
            category = BenefitCategory.LOUNGE,
            cadence = BenefitCadence.Ongoing,
            isNonDollarPerk = true,
            enrollmentRequired = false,
        )
        val statusPerk = BenefitTemplate(
            id = "hilton-gold",
            title = "Hilton Gold Status",
            shortSummary = "Complimentary elite status",
            category = BenefitCategory.STATUS,
            cadence = BenefitCadence.Ongoing,
            isNonDollarPerk = true,
            enrollmentRequired = true,
        )
        val template = CardTemplate(
            id = "amex-plat",
            name = "Amex Platinum",
            issuer = "American Express",
            annualFee = 895.0,
            accentColorHex = "#E2E8F0",
            secondaryColorHex = "#94A3B8",
            cardFinish = CardFinish.PLATINUM,
            benefits = listOf(hotelCredit, loungePerk, statusPerk),
        )
        val card = UserCard(
            id = "card-plat",
            templateId = "amex-plat",
            customName = "Amex Plat",
            issuer = "American Express",
            cardholderId = "p1",
            baseAnnualFee = 895.0,
            anniversaryMonth = 1,
            anniversaryDay = 1,
            benefitOverrides = mapOf(
                // User values $300 hotel credit at $180 (60%)
                "hotel" to BenefitOverride(personalValuationOverride = 180.0),
                // User values Centurion Lounge (no enrollment required -> active) at $250
                "lounge" to BenefitOverride(personalValuationOverride = 250.0),
                // Hilton Gold requires enrollment, NOT yet enrolled -> should NOT count yet!
                "hilton-gold" to BenefitOverride(personalValuationOverride = 100.0, isEnrolled = false),
            ),
        )
        // Partial redemption: $150 of $300 H2 hotel credit -> face=$150, true=$150 * (180/300) = $90
        val redemptions = listOf(
            RedemptionRecord("r1", "card-plat", "hotel", "2026-H2", 150.0, "2026-10-12"),
        )

        val scorecard = RecoupmentCalculator.calculateCardScorecard(
            userCard = card,
            template = template,
            cardRedemptions = redemptions,
            settings = RecoupmentSettings(windowMode = RecoupmentWindowMode.CALENDAR_YEAR),
            referenceDate = LocalDate(2026, 12, 28),
        )

        assertEquals(1, scorecard.creditStatuses.size)
        assertEquals(2, scorecard.ongoingPerkStatuses.size)
        // Face recouped: ONLY $150 from hotel credit (ongoing perks are $0 face)
        assertEquals(150.0, scorecard.faceValueRecouped)
        // True recouped: $90 (proportional hotel) + $250 (active lounge) + $0 (unenrolled Hilton Gold) = $340
        assertEquals(340.0, scorecard.trueValueRecouped)
        assertEquals(745.0, scorecard.netEffectiveFeeFace)
        assertEquals(555.0, scorecard.netEffectiveFeeTrue)

        // Now enroll Hilton Gold -> trueValueRecouped increases by $100 to $440, face stays $150
        val enrolledCard = card.copy(
            benefitOverrides = card.benefitOverrides + (
                "hilton-gold" to BenefitOverride(personalValuationOverride = 100.0, isEnrolled = true)
            ),
        )
        val enrolledScorecard = RecoupmentCalculator.calculateCardScorecard(
            userCard = enrolledCard,
            template = template,
            cardRedemptions = redemptions,
            settings = RecoupmentSettings(windowMode = RecoupmentWindowMode.CALENDAR_YEAR),
            referenceDate = LocalDate(2026, 12, 28),
        )
        assertEquals(150.0, enrolledScorecard.faceValueRecouped)
        assertEquals(440.0, enrolledScorecard.trueValueRecouped)
    }

    // -------------------------------------------------------------------------
    // 4. Multi-Year Credits (Global Entry): Amortized vs Full-Year
    // -------------------------------------------------------------------------

    @Test
    fun multiYearGlobalEntryAmortizedVsFullYear() {
        val globalEntry = BenefitTemplate(
            id = "ge",
            title = "Global Entry / TSA PreCheck",
            shortSummary = "$120 every 4 years",
            category = BenefitCategory.TRAVEL,
            cadence = BenefitCadence.MultiYear(amount = 120.0, cycleYears = 4),
        )
        val template = CardTemplate(
            id = "vx",
            name = "Venture X",
            issuer = "Capital One",
            annualFee = 395.0,
            accentColorHex = "#0F172A",
            secondaryColorHex = "#334155",
            benefits = listOf(globalEntry),
        )
        val card = UserCard(
            id = "card-vx",
            templateId = "vx",
            customName = "Venture X",
            issuer = "Capital One",
            cardholderId = "p1",
            baseAnnualFee = 395.0,
            anniversaryMonth = 1,
            anniversaryDay = 1,
            benefitOverrides = mapOf(
                // User values $120 Global Entry at $80 over 4 years ($20/yr amortized)
                "ge" to BenefitOverride(personalValuationOverride = 80.0),
            ),
        )
        // Redeemed in 2024 (2 years before 2026 reference date — still inside 4-year cycle)
        val priorYearRedemption = listOf(
            RedemptionRecord("r-ge", "card-vx", "ge", "MY-2024", 120.0, "2024-06-15"),
        )
        val refDate = LocalDate(2026, 12, 28)

        // Amortized = true -> counts $120/4 = $30 face, $80/4 = $20 true in 2026
        val amortized = RecoupmentCalculator.calculateCardScorecard(
            userCard = card,
            template = template,
            cardRedemptions = priorYearRedemption,
            settings = RecoupmentSettings(
                windowMode = RecoupmentWindowMode.CALENDAR_YEAR,
                amortizeMultiYearCredits = true,
            ),
            referenceDate = refDate,
        )
        assertEquals(30.0, amortized.faceValueRecouped)
        assertEquals(20.0, amortized.trueValueRecouped)
        assertTrue(amortized.creditStatuses.single().isFullyUsed)

        // Amortized = false -> $0 in 2026 since redeemed in 2024, not 2026
        val nonAmortizedPriorYear = RecoupmentCalculator.calculateCardScorecard(
            userCard = card,
            template = template,
            cardRedemptions = priorYearRedemption,
            settings = RecoupmentSettings(
                windowMode = RecoupmentWindowMode.CALENDAR_YEAR,
                amortizeMultiYearCredits = false,
            ),
            referenceDate = refDate,
        )
        assertEquals(0.0, nonAmortizedPriorYear.faceValueRecouped)
        assertEquals(0.0, nonAmortizedPriorYear.trueValueRecouped)
        assertTrue(nonAmortizedPriorYear.creditStatuses.single().isFullyUsed)

        // Amortized = false + redeemed IN 2026 -> full $120 face, $80 true in 2026
        val currentYearRedemption = listOf(
            RedemptionRecord("r-ge-26", "card-vx", "ge", "MY-2026", 120.0, "2026-04-01"),
        )
        val nonAmortizedCurrentYear = RecoupmentCalculator.calculateCardScorecard(
            userCard = card,
            template = template,
            cardRedemptions = currentYearRedemption,
            settings = RecoupmentSettings(
                windowMode = RecoupmentWindowMode.CALENDAR_YEAR,
                amortizeMultiYearCredits = false,
            ),
            referenceDate = refDate,
        )
        assertEquals(120.0, nonAmortizedCurrentYear.faceValueRecouped)
        assertEquals(80.0, nonAmortizedCurrentYear.trueValueRecouped)
    }

    // -------------------------------------------------------------------------
    // 5. AU Fee + Retention Offer Math, Hidden Benefits, Player 2 Filtering
    // -------------------------------------------------------------------------

    @Test
    fun effectiveFeeHiddenBenefitsAndPlayerTwoFiltering() {
        val b1 = BenefitTemplate("b1", "Dining Credit", "$120/yr", BenefitCategory.DINING, BenefitCadence.Monthly(10.0))
        val b2 = BenefitTemplate("b2", "Equinox Credit", "$300/yr", BenefitCategory.LIFESTYLE, BenefitCadence.CalendarYear(300.0))
        val template = CardTemplate(
            id = "plat",
            name = "Platinum",
            issuer = "American Express",
            annualFee = 895.0,
            defaultAuFee = 195.0,
            accentColorHex = "#E2E8F0",
            secondaryColorHex = "#94A3B8",
            benefits = listOf(b1, b2),
        )

        // P1: $895 base + $195 AU - $350 retention = $740 effective annual fee; hides b2 via hiddenBenefitIds
        val p1Card = UserCard(
            id = "p1-plat",
            templateId = "plat",
            customName = "P1 Platinum",
            issuer = "American Express",
            cardholderId = "p1",
            baseAnnualFee = 895.0,
            authorizedUserFee = 195.0,
            retentionOfferCredit = 350.0,
            anniversaryMonth = 1,
            anniversaryDay = 1,
            hiddenBenefitIds = setOf("b2"),
        )

        // P2: $95 base + $0 AU - $150 retention -> clamped to $0 effective fee; hides b1 via BenefitOverride.isHidden
        val p2Card = UserCard(
            id = "p2-card",
            templateId = "plat",
            customName = "P2 Card",
            issuer = "American Express",
            cardholderId = "p2",
            baseAnnualFee = 95.0,
            authorizedUserFee = 0.0,
            retentionOfferCredit = 150.0,
            anniversaryMonth = 1,
            anniversaryDay = 1,
            benefitOverrides = mapOf("b1" to BenefitOverride(isHidden = true)),
        )

        val templates = mapOf("plat" to template)
        val settings = RecoupmentSettings(windowMode = RecoupmentWindowMode.CALENDAR_YEAR)
        val refDate = LocalDate(2026, 12, 28)

        // Combined portfolio
        val allSummary = RecoupmentCalculator.calculatePortfolioSummary(
            cards = listOf(p1Card, p2Card),
            templatesById = templates,
            redemptions = emptyList(),
            settings = settings,
            referenceDate = refDate,
            cardholderFilterId = null,
        )
        assertEquals(2, allSummary.cardScorecards.size)
        assertEquals(740.0, allSummary.totalEffectiveAnnualFees)
        assertEquals(740.0, allSummary.cardScorecards[0].effectiveAnnualFee)
        assertEquals(0.0, allSummary.cardScorecards[1].effectiveAnnualFee)

        // Hidden benefits excluded from active statuses & totals, but retrievable via helper
        assertEquals(listOf("b1"), allSummary.cardScorecards[0].creditStatuses.map { it.benefit.id })
        assertEquals(120.0, allSummary.cardScorecards[0].totalAvailableFaceValue)
        assertEquals(listOf("b2"), RecoupmentCalculator.hiddenBenefitsForCard(p1Card, template).map { it.id })

        assertEquals(listOf("b2"), allSummary.cardScorecards[1].creditStatuses.map { it.benefit.id })
        assertEquals(listOf("b1"), RecoupmentCalculator.hiddenBenefitsForCard(p2Card, template).map { it.id })

        // Player 2 filter isolates P2 only
        val p2Summary = RecoupmentCalculator.calculatePortfolioSummary(
            cards = listOf(p1Card, p2Card),
            templatesById = templates,
            redemptions = emptyList(),
            settings = settings,
            referenceDate = refDate,
            cardholderFilterId = "p2",
        )
        assertEquals(1, p2Summary.cardScorecards.size)
        assertEquals("p2-card", p2Summary.cardScorecards.single().userCard.id)
        assertEquals(0.0, p2Summary.totalEffectiveAnnualFees)
    }

    // -------------------------------------------------------------------------
    // 6. ExpiringSoonEngine Sorting & ICS Calendar RFC 5545 Export
    // -------------------------------------------------------------------------

    @Test
    fun expiringSoonEngineSortsByUrgencyThenRemainingValueAndExportsValidIcs() {
        val monthlySmall = BenefitTemplate("m-small", "Dunkin' Credit", "$7/mo", BenefitCategory.DINING, BenefitCadence.Monthly(7.0))
        val monthlyBig = BenefitTemplate("m-big", "Uber Cash", "$35 in Dec", BenefitCategory.TRAVEL, BenefitCadence.Monthly(15.0, decemberAmountOverride = 35.0))
        val annualEarly = BenefitTemplate("ann-early", "Anniversary Travel", "$300/yr", BenefitCategory.TRAVEL, BenefitCadence.AnniversaryYear(300.0))
        val usedCredit = BenefitTemplate("used", "Used Credit", "$50", BenefitCategory.SHOPPING, BenefitCadence.SemiAnnual(50.0))

        val template = CardTemplate(
            id = "t1",
            name = "Test Card",
            issuer = "Amex",
            annualFee = 500.0,
            accentColorHex = "#D4AF37",
            secondaryColorHex = "#1E293B",
            benefits = listOf(monthlySmall, monthlyBig, annualEarly, usedCredit),
        )
        // Anniversary Jan 10 -> anniversary ends Jan 9, 2027 (12 days from Dec 28, 2026)
        val card = UserCard(
            id = "c1",
            templateId = "t1",
            customName = "Amex Gold",
            issuer = "American Express",
            cardholderId = "p1",
            baseAnnualFee = 325.0,
            anniversaryMonth = 1,
            anniversaryDay = 10,
        )
        val redemptions = listOf(
            RedemptionRecord("r-used", "c1", "used", "2026-H2", 50.0, "2026-10-01"),
            // Partially used Uber Cash ($10 of $35 -> $25 remaining)
            RedemptionRecord("r-uber", "c1", "m-big", "2026-12", 10.0, "2026-12-05"),
        )
        val refDate = LocalDate(2026, 12, 28)

        val summary = RecoupmentCalculator.calculatePortfolioSummary(
            cards = listOf(card),
            templatesById = mapOf("t1" to template),
            redemptions = redemptions,
            settings = RecoupmentSettings(windowMode = RecoupmentWindowMode.ANNIVERSARY_YEAR),
            referenceDate = refDate,
        )

        // Fully used credit must NOT appear in expiring soon
        assertFalse(summary.expiringSoonItems.any { it.benefitStatus.benefit.id == "used" })

        // Expected order:
        // 1. m-big (3 days remaining, $25 remaining)
        // 2. m-small (3 days remaining, $7 remaining)
        // 3. ann-early (12 days remaining, $300 remaining)
        assertEquals(
            listOf("m-big", "m-small", "ann-early"),
            summary.expiringSoonItems.map { it.benefitStatus.benefit.id },
        )
        assertEquals(3, summary.expiringSoonItems[0].benefitStatus.daysRemaining)
        assertEquals(25.0, summary.expiringSoonItems[0].benefitStatus.faceRemaining)
        assertEquals(12, summary.expiringSoonItems[2].benefitStatus.daysRemaining)

        // Verify direct ExpiringSoonEngine helper matches
        val direct = ExpiringSoonEngine.expiringSoonForPortfolio(
            cards = listOf(card),
            templatesById = mapOf("t1" to template),
            redemptions = redemptions,
            settings = RecoupmentSettings(windowMode = RecoupmentWindowMode.ANNIVERSARY_YEAR),
            referenceDate = refDate,
        )
        assertEquals(summary.expiringSoonItems, direct)

        // Verify RFC 5545 .ics export
        val ics = IcsCalendarExporter.exportPortfolio(
            summary = summary,
            referenceDate = refDate,
            reminderDaysBefore = 3,
        )
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(ics.endsWith("END:VCALENDAR\r\n"))
        assertTrue(ics.contains("VERSION:2.0\r\n"))
        assertTrue(ics.contains("BEGIN:VEVENT\r\n"))
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20261231\r\n"))
        assertTrue(ics.contains("DTEND;VALUE=DATE:20270101\r\n"))
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20270109\r\n"))
        assertTrue(ics.contains("BEGIN:VALARM\r\n"))
        assertTrue(ics.contains("ACTION:DISPLAY\r\n"))
        assertTrue(ics.contains("TRIGGER:-P3D\r\n"))
        assertTrue(ics.contains("END:VALARM\r\n"))
        assertTrue(ics.contains("END:VEVENT\r\n"))
        assertTrue(ics.contains("Use \$25 Uber Cash (Amex Gold)"))
        // Exactly 3 VEVENT blocks (used credit excluded)
        assertEquals(3, Regex("BEGIN:VEVENT").findAll(ics).count())
    }
}
