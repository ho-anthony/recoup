package com.recoup.app

import com.recoup.app.data.catalog.Curated2026Catalog
import com.recoup.app.data.firebase.FirebaseConfig
import com.recoup.app.domain.model.AuthState
import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.BenefitCategory
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.domain.model.ThemeMode
import com.recoup.app.platform.InMemoryLocalStore
import com.recoup.app.platform.PlatformFileExporter
import com.recoup.app.platform.PlatformUrlOpener
import com.recoup.app.state.AppRoute
import com.recoup.app.state.CustomBenefitDraft
import com.recoup.app.state.CustomCardDraft
import com.recoup.app.state.MainTab
import com.recoup.app.state.OnboardingCardDraft
import com.recoup.app.state.RecoupViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RecoupViewModelTest {

    private class FakeUrlOpener : PlatformUrlOpener {
        val openedUrls = mutableListOf<String>()
        override fun openUrl(url: String): Boolean {
            openedUrls.add(url)
            return true
        }
    }

    private class FakeFileExporter : PlatformFileExporter {
        data class ExportedFile(val fileName: String, val mimeType: String, val content: String)

        val exports = mutableListOf<ExportedFile>()
        override fun exportFile(fileName: String, mimeType: String, content: String): Boolean {
            exports.add(ExportedFile(fileName, mimeType, content))
            return true
        }
    }

    private data class Harness(
        val vm: RecoupViewModel,
        val store: InMemoryLocalStore,
        val urlOpener: FakeUrlOpener,
        val fileExporter: FakeFileExporter,
    )

    private fun TestScope.createHarness(
        store: InMemoryLocalStore = InMemoryLocalStore(),
        referenceDate: LocalDate = LocalDate(2026, 12, 28),
    ): Harness {
        val urlOpener = FakeUrlOpener()
        val fileExporter = FakeFileExporter()
        var nowMs = 1_766_900_000_000L
        val vm = RecoupViewModel.create(
            scope = backgroundScope,
            firebaseConfig = FirebaseConfig.Unconfigured,
            localStore = store,
            urlOpener = urlOpener,
            fileExporter = fileExporter,
            dateProvider = { referenceDate },
            clockMillis = { nowMs++ },
        )
        advanceUntilIdle()
        return Harness(vm, store, urlOpener, fileExporter)
    }

    @Test
    fun guestModeZeroAssumptionOnboardingAndMainRouting() = runTest(UnconfinedTestDispatcher()) {
        val h = createHarness()

        // Initially unauthenticated on AUTH route with full 10-card 2026 catalog loaded
        assertEquals(AppRoute.AUTH, h.vm.uiState.value.route)
        assertIs<AuthState.Unauthenticated>(h.vm.uiState.value.authState)
        assertEquals(10, h.vm.uiState.value.catalog.size)

        // Enter guest mode -> lands on ONBOARDING with zero pre-populated cards
        h.vm.enterGuestMode()
        advanceUntilIdle()
        assertIs<AuthState.Guest>(h.vm.uiState.value.authState)
        assertEquals(AppRoute.ONBOARDING, h.vm.uiState.value.route)
        assertTrue(h.vm.uiState.value.portfolio.cardScorecards.isEmpty())

        // Search catalog for Platinum
        h.vm.updateCatalogSearch("Platinum")
        assertTrue(h.vm.uiState.value.catalog.any { it.id == "amex_platinum_personal" })

        // Select Amex Platinum + a Custom Card and complete onboarding
        val platTemplate = Curated2026Catalog.findCard("amex_platinum_personal")!!
        h.vm.completeOnboarding(
            selectedCards = listOf(
                OnboardingCardDraft(
                    template = platTemplate,
                    cardholderId = "p1",
                    anniversaryMonth = 1,
                    anniversaryDay = 1,
                ),
            ),
            customCards = listOf(
                CustomCardDraft(
                    name = "Bilt Mastercard",
                    issuer = "Wells Fargo",
                    annualFee = 0.0,
                    cardholderId = "p1",
                    anniversaryMonth = 6,
                    anniversaryDay = 15,
                    finish = CardFinish.OBSIDIAN,
                ),
            ),
        )
        advanceUntilIdle()

        assertEquals(AppRoute.MAIN, h.vm.uiState.value.route)
        assertEquals(MainTab.OVERVIEW, h.vm.uiState.value.activeTab)
        assertEquals(2, h.vm.uiState.value.portfolio.cardScorecards.size)
        assertEquals(895.0, h.vm.uiState.value.portfolio.totalEffectiveAnnualFees)
        assertEquals("", h.vm.uiState.value.catalogSearchQuery)
    }

    @Test
    fun quickTogglePartialAmountEnrollmentValuationNotesHideAndCustomBenefitFlows() = runTest(UnconfinedTestDispatcher()) {
        val h = createHarness()
        h.vm.enterGuestMode()
        val platTemplate = Curated2026Catalog.findCard("amex_platinum_personal")!!
        h.vm.completeOnboarding(
            selectedCards = listOf(
                OnboardingCardDraft(
                    template = platTemplate,
                    cardholderId = "p1",
                    anniversaryMonth = 1,
                    anniversaryDay = 1,
                ),
            ),
        )
        advanceUntilIdle()

        val cardId = h.vm.uiState.value.portfolio.cardScorecards.single().userCard.id
        h.vm.openCardDetail(cardId)
        assertEquals(cardId, h.vm.uiState.value.selectedCardId)

        // Pick a Monthly credit (Uber Cash: $15/mo, $35 in Dec -> on Dec 28, allowance = $35)
        val uberCredit = h.vm.uiState.value.selectedCardScorecard!!.creditStatuses
            .first { it.benefit.cadence is BenefitCadence.Monthly && it.faceAllowance == 35.0 }
        val uberId = uberCredit.benefit.id

        // Open benefit detail sheet
        h.vm.openBenefitDetail(cardId, uberId)
        assertEquals(uberId, h.vm.uiState.value.selectedBenefitStatus?.benefit?.id)

        // Partial amount used ($20 of $35)
        h.vm.setBenefitAmountUsed(cardId, uberId, 20.0, "Uber Eats dinner")
        advanceUntilIdle()
        assertEquals(20.0, h.vm.uiState.value.selectedBenefitStatus!!.faceUsed)
        assertFalse(h.vm.uiState.value.selectedBenefitStatus!!.isFullyUsed)
        assertEquals(1, h.vm.uiState.value.selectedBenefitStatus!!.pastRedemptions.size)

        // Quick toggle -> marks full $35 used
        h.vm.quickToggleBenefitUsed(cardId, uberId)
        advanceUntilIdle()
        assertEquals(35.0, h.vm.uiState.value.selectedBenefitStatus!!.faceUsed)
        assertTrue(h.vm.uiState.value.selectedBenefitStatus!!.isFullyUsed)
        assertEquals(35.0, h.vm.uiState.value.portfolio.totalFaceRecouped)

        // Personal valuation override ($25 for the $35 Dec credit) + notes
        h.vm.updateBenefitValuationAndNotes(
            userCardId = cardId,
            benefitId = uberId,
            personalValuation = 25.0,
            personalNotes = "Use for airport rides",
        )
        advanceUntilIdle()
        assertEquals(35.0, h.vm.uiState.value.portfolio.totalFaceRecouped)
        assertEquals(25.0, h.vm.uiState.value.portfolio.totalTrueRecouped)
        assertEquals("Use for airport rides", h.vm.uiState.value.selectedBenefitStatus!!.personalNotes)

        // Quick toggle again -> clears redemption back to $0
        h.vm.quickToggleBenefitUsed(cardId, uberId)
        advanceUntilIdle()
        assertEquals(0.0, h.vm.uiState.value.selectedBenefitStatus!!.faceUsed)
        assertEquals(0.0, h.vm.uiState.value.portfolio.totalFaceRecouped)

        // Ongoing perk requiring enrollment -> enroll + personal valuation adds to trueValueRecouped only
        val enrolledPerk = h.vm.uiState.value.selectedCardScorecard!!.ongoingPerkStatuses
            .first { it.benefit.enrollmentRequired }
        h.vm.updateBenefitValuationAndNotes(cardId, enrolledPerk.benefit.id, 150.0, "Great value")
        advanceUntilIdle()
        assertEquals(0.0, h.vm.uiState.value.portfolio.totalTrueRecouped) // not yet enrolled
        h.vm.toggleBenefitEnrolled(cardId, enrolledPerk.benefit.id, true)
        advanceUntilIdle()
        assertEquals(0.0, h.vm.uiState.value.portfolio.totalFaceRecouped)
        assertEquals(150.0, h.vm.uiState.value.portfolio.totalTrueRecouped)

        // Hide and unhide Uber credit
        h.vm.setBenefitHidden(cardId, uberId, true)
        advanceUntilIdle()
        assertNull(h.vm.uiState.value.selectedBenefitRef) // sheet auto-closed on hide
        assertTrue(h.vm.uiState.value.selectedCardHiddenBenefits.any { it.id == uberId })

        h.vm.setBenefitHidden(cardId, uberId, false)
        advanceUntilIdle()
        assertFalse(h.vm.uiState.value.selectedCardHiddenBenefits.any { it.id == uberId })

        // Add & delete a custom benefit
        h.vm.saveCustomBenefit(
            userCardId = cardId,
            draft = CustomBenefitDraft(
                title = "Amex Offer: Streaming",
                shortSummary = "$25 statement credit",
                category = BenefitCategory.ENTERTAINMENT,
                cadence = BenefitCadence.CalendarYear(25.0),
            ),
        )
        advanceUntilIdle()
        val customBenefit = h.vm.uiState.value.selectedCardScorecard!!.creditStatuses
            .firstOrNull { it.benefit.title == "Amex Offer: Streaming" }
        assertNotNull(customBenefit)
        h.vm.deleteCustomBenefit(cardId, customBenefit.benefit.id)
        advanceUntilIdle()
        assertNull(
            h.vm.uiState.value.selectedCardScorecard!!.creditStatuses
                .firstOrNull { it.benefit.id == customBenefit.benefit.id },
        )
    }

    @Test
    fun cardholderProfilesSettingsIcsExportUrlOpenerAndGuestUpgradePreserveAllData() = runTest(UnconfinedTestDispatcher()) {
        val h = createHarness()
        h.vm.enterGuestMode()

        // Add Player 2 profile
        h.vm.addCardholderProfile("Partner (P2)")
        advanceUntilIdle()
        val p2 = h.vm.uiState.value.cardholderProfiles.first { it.name == "Partner (P2)" }

        // Add CSR for P1 and Amex Gold for P2
        val csr = Curated2026Catalog.findCard("chase_sapphire_reserve")!!
        val gold = Curated2026Catalog.findCard("amex_gold")!!
        h.vm.completeOnboarding(
            selectedCards = listOf(
                OnboardingCardDraft(csr, cardholderId = "p1", anniversaryMonth = 3, anniversaryDay = 15),
                OnboardingCardDraft(gold, cardholderId = p2.id, anniversaryMonth = 6, anniversaryDay = 1),
            ),
        )
        advanceUntilIdle()
        assertEquals(2, h.vm.uiState.value.portfolio.cardScorecards.size)

        // Update card fees (AU + retention offer) on CSR
        val csrCard = h.vm.uiState.value.portfolio.cardScorecards.first { it.userCard.templateId == csr.id }.userCard
        h.vm.updateCardFeesAndMeta(
            cardId = csrCard.id,
            customName = "My Sapphire Reserve",
            cardholderId = "p1",
            baseAnnualFee = 795.0,
            authorizedUserFee = 195.0,
            retentionOfferCredit = 150.0,
            anniversaryMonth = 3,
            anniversaryDay = 15,
        )
        advanceUntilIdle()
        val updatedCsr = h.vm.uiState.value.portfolio.cardScorecards.first { it.userCard.id == csrCard.id }
        assertEquals(840.0, updatedCsr.effectiveAnnualFee)

        // Mark a credit used on CSR so we verify redemptions migrate too
        val firstCreditId = updatedCsr.creditStatuses.first().benefit.id
        h.vm.quickToggleBenefitUsed(csrCard.id, firstCreditId)
        advanceUntilIdle()
        val recoupedBeforeUpgrade = h.vm.uiState.value.portfolio.totalFaceRecouped
        assertTrue(recoupedBeforeUpgrade > 0.0)

        // Filter to Player 2 -> only Amex Gold visible
        h.vm.selectCardholderFilter(p2.id)
        assertEquals(1, h.vm.uiState.value.portfolio.cardScorecards.size)
        assertEquals(gold.id, h.vm.uiState.value.portfolio.cardScorecards.single().userCard.templateId)
        h.vm.selectCardholderFilter(null)

        // Toggle settings
        h.vm.setWindowMode(RecoupmentWindowMode.CALENDAR_YEAR)
        h.vm.setAmortizeMultiYear(false)
        h.vm.setThemeMode(ThemeMode.LIGHT)
        advanceUntilIdle()
        assertEquals(RecoupmentWindowMode.CALENDAR_YEAR, h.vm.uiState.value.settings.windowMode)
        assertFalse(h.vm.uiState.value.settings.amortizeMultiYearCredits)
        assertEquals(ThemeMode.LIGHT, h.vm.uiState.value.settings.themeMode)

        // Export .ics and open external URL
        h.vm.exportExpiringIcs()
        assertEquals(1, h.fileExporter.exports.size)
        assertEquals(RecoupViewModel.ICS_FILE_NAME, h.fileExporter.exports.single().fileName)
        assertTrue(h.fileExporter.exports.single().content.contains("BEGIN:VCALENDAR"))
        assertTrue(h.vm.uiState.value.statusBanner?.contains("Exported") == true)

        h.vm.openExternalUrl("https://www.americanexpress.com")
        assertEquals(listOf("https://www.americanexpress.com"), h.urlOpener.openedUrls)

        // Upgrade Guest -> permanent account and verify 100% of cards, redemptions, profiles & settings preserved!
        h.vm.upgradeGuestToAccount("member@recoup.app", "strongPass123", "Alex")
        advanceUntilIdle()
        val authAfter = assertIs<AuthState.Authenticated>(h.vm.uiState.value.authState)
        assertEquals("member@recoup.app", authAfter.user.email)
        assertFalse(authAfter.user.isGuest)
        assertEquals(AppRoute.MAIN, h.vm.uiState.value.route)
        assertEquals(2, h.vm.uiState.value.portfolio.cardScorecards.size)
        assertEquals(2, h.vm.uiState.value.cardholderProfiles.size)
        assertEquals(ThemeMode.LIGHT, h.vm.uiState.value.settings.themeMode)
        assertEquals(RecoupmentWindowMode.CALENDAR_YEAR, h.vm.uiState.value.settings.windowMode)
        assertTrue(h.vm.uiState.value.portfolio.totalFaceRecouped > 0.0)

        // Re-instantiate ViewModel against same store -> restores authenticated session & data seamlessly
        val restored = createHarness(store = h.store)
        assertIs<AuthState.Authenticated>(restored.vm.uiState.value.authState)
        assertEquals(AppRoute.MAIN, restored.vm.uiState.value.route)
        assertEquals(2, restored.vm.uiState.value.portfolio.cardScorecards.size)
        assertEquals(ThemeMode.LIGHT, restored.vm.uiState.value.settings.themeMode)

        // Sign out returns to AUTH route
        restored.vm.signOut()
        advanceUntilIdle()
        assertEquals(AppRoute.AUTH, restored.vm.uiState.value.route)
        assertIs<AuthState.Unauthenticated>(restored.vm.uiState.value.authState)
    }

    @Test
    fun deleteCardAndDeleteRedemptionRecordCleanUpState() = runTest(UnconfinedTestDispatcher()) {
        val h = createHarness()
        h.vm.enterGuestMode()
        val gold = Curated2026Catalog.findCard("amex_gold")!!
        h.vm.addCardFromTemplate(
            OnboardingCardDraft(gold, cardholderId = "p1", anniversaryMonth = 1, anniversaryDay = 1),
        )
        advanceUntilIdle()

        val cardId = h.vm.uiState.value.portfolio.cardScorecards.single().userCard.id
        val benefitId = h.vm.uiState.value.portfolio.cardScorecards.single().creditStatuses.first().benefit.id
        h.vm.openCardDetail(cardId)
        h.vm.openBenefitDetail(cardId, benefitId)
        h.vm.setBenefitAmountUsed(cardId, benefitId, 5.0, "Coffee")
        advanceUntilIdle()

        val redemptionId = h.vm.uiState.value.selectedBenefitStatus!!.pastRedemptions.single().id
        h.vm.deleteRedemptionRecord(redemptionId)
        advanceUntilIdle()
        assertTrue(h.vm.uiState.value.selectedBenefitStatus!!.pastRedemptions.isEmpty())

        h.vm.deleteCard(cardId)
        advanceUntilIdle()
        assertTrue(h.vm.uiState.value.portfolio.cardScorecards.isEmpty())
        assertNull(h.vm.uiState.value.selectedCardId)
        assertNull(h.vm.uiState.value.selectedBenefitRef)
    }
}
