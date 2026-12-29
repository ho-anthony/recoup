package com.recoup.app

import com.recoup.app.data.firebase.FirebaseAuthApi
import com.recoup.app.data.firebase.FirebaseAuthException
import com.recoup.app.data.firebase.FirebaseConfig
import com.recoup.app.data.firebase.FirestoreApi
import com.recoup.app.data.firebase.FirestoreValueCodec
import com.recoup.app.data.repository.AuthRepository
import com.recoup.app.data.repository.CatalogRepository
import com.recoup.app.data.repository.PortfolioRepository
import com.recoup.app.domain.model.AuthState
import com.recoup.app.domain.model.AuthUser
import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.BenefitCategory
import com.recoup.app.domain.model.BenefitOverride
import com.recoup.app.domain.model.BenefitTemplate
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.CardholderProfile
import com.recoup.app.domain.model.PortfolioSnapshot
import com.recoup.app.domain.model.RecoupmentSettings
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.domain.model.RedemptionRecord
import com.recoup.app.domain.model.ThemeMode
import com.recoup.app.domain.model.UserCard
import com.recoup.app.platform.InMemoryLocalStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FirebaseRepositoryTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private val testConfig = FirebaseConfig(
        apiKey = "test-api-key",
        projectId = "recoup-test-proj",
    )

    // -------------------------------------------------------------------------
    // 1. FirebaseConfig tests
    // -------------------------------------------------------------------------

    @Test
    fun firebaseConfigUnconfiguredAndEmulatorUrls() {
        assertFalse(FirebaseConfig.Unconfigured.isConfigured)
        assertFalse(FirebaseConfig(apiKey = "only-key", projectId = "").isConfigured)
        assertFalse(FirebaseConfig(apiKey = "", projectId = "only-proj").isConfigured)
        assertTrue(testConfig.isConfigured)

        val emulator = FirebaseConfig.emulator(projectId = "demo-recoup", host = "10.0.2.2")
        assertTrue(emulator.isConfigured)
        assertEquals("http://10.0.2.2:9099/identitytoolkit.googleapis.com/v1", emulator.authBaseUrl)
        assertEquals("http://10.0.2.2:9099/securetoken.googleapis.com/v1", emulator.tokenBaseUrl)
        assertEquals("http://10.0.2.2:8080/v1", emulator.firestoreBaseUrl)
    }

    // -------------------------------------------------------------------------
    // 2. FirebaseAuthApi REST endpoint, payload & error handling tests
    // -------------------------------------------------------------------------

    @Test
    fun firebaseAuthApiSignUpSignInGoogleAndRefreshEndpoints() = runTest {
        val capturedUrls = mutableListOf<String>()
        val capturedBodies = mutableListOf<JsonObject>()

        val engine = MockEngine { request ->
            val url = request.url.toString()
            capturedUrls.add(url)
            val bodyText = request.body.toByteArray().decodeToString()
            capturedBodies.add(json.parseToJsonElement(bodyText).jsonObject)
            assertEquals(HttpMethod.Post, request.method)

            when {
                url.contains("/accounts:signUp") -> respond(
                    content = """
                        {
                          "localId": "uid-signup-1",
                          "email": "alice@example.com",
                          "idToken": "id-tok-signup",
                          "refreshToken": "ref-tok-signup",
                          "expiresIn": "3600"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )

                url.contains("/accounts:signInWithPassword") -> respond(
                    content = """
                        {
                          "localId": "uid-signin-1",
                          "email": "alice@example.com",
                          "displayName": "Alice",
                          "idToken": "id-tok-signin",
                          "refreshToken": "ref-tok-signin",
                          "expiresIn": "3600"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )

                url.contains("/accounts:signInWithIdp") -> respond(
                    content = """
                        {
                          "localId": "uid-google-1",
                          "email": "alice.google@gmail.com",
                          "fullName": "Alice Google",
                          "idToken": "id-tok-google",
                          "refreshToken": "ref-tok-google",
                          "expiresIn": "3600"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )

                url.contains("/token") -> respond(
                    content = """
                        {
                          "user_id": "uid-google-1",
                          "id_token": "id-tok-refreshed",
                          "refresh_token": "ref-tok-refreshed",
                          "expires_in": "3600"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )

                else -> error("Unexpected URL: $url")
            }
        }

        val api = FirebaseAuthApi(config = testConfig, httpClient = HttpClient(engine))

        // Sign Up
        val signedUp = api.signUpWithEmail("alice@example.com", "secret123").getOrThrow()
        assertEquals("uid-signup-1", signedUp.uid)
        assertEquals("alice@example.com", signedUp.email)
        assertFalse(signedUp.isGuest)
        assertEquals("id-tok-signup", signedUp.idToken)
        assertEquals(
            "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=test-api-key",
            capturedUrls[0],
        )
        assertEquals("alice@example.com", capturedBodies[0]["email"]?.jsonPrimitive?.content)
        assertEquals("secret123", capturedBodies[0]["password"]?.jsonPrimitive?.content)
        assertEquals("true", capturedBodies[0]["returnSecureToken"]?.jsonPrimitive?.content)

        // Sign In
        val signedIn = api.signInWithEmail("alice@example.com", "secret123").getOrThrow()
        assertEquals("uid-signin-1", signedIn.uid)
        assertEquals("Alice", signedIn.displayName)
        assertEquals(
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=test-api-key",
            capturedUrls[1],
        )

        // Google IdP
        val googleUser = api.signInWithGoogleIdToken("google.jwt.token").getOrThrow()
        assertEquals("uid-google-1", googleUser.uid)
        assertEquals("alice.google@gmail.com", googleUser.email)
        assertEquals("Alice Google", googleUser.displayName)
        assertEquals(
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=test-api-key",
            capturedUrls[2],
        )
        assertEquals(
            "id_token=google.jwt.token&providerId=google.com",
            capturedBodies[2]["postBody"]?.jsonPrimitive?.content,
        )
        assertEquals("true", capturedBodies[2]["returnIdpCredential"]?.jsonPrimitive?.content)

        // Refresh Token
        val refreshed = api.refreshIdToken("ref-tok-google", existingUser = googleUser).getOrThrow()
        assertEquals("uid-google-1", refreshed.uid)
        assertEquals("alice.google@gmail.com", refreshed.email)
        assertEquals("Alice Google", refreshed.displayName)
        assertEquals("id-tok-refreshed", refreshed.idToken)
        assertEquals("ref-tok-refreshed", refreshed.refreshToken)
        assertEquals(
            "https://securetoken.googleapis.com/v1/token?key=test-api-key",
            capturedUrls[3],
        )
        assertEquals("refresh_token", capturedBodies[3]["grant_type"]?.jsonPrimitive?.content)
        assertEquals("ref-tok-google", capturedBodies[3]["refresh_token"]?.jsonPrimitive?.content)
    }

    @Test
    fun firebaseAuthApiParsesErrorMessagesCleanly() = runTest {
        val errorQueue = ArrayDeque(
            listOf(
                "EMAIL_EXISTS",
                "INVALID_LOGIN_CREDENTIALS",
                "WEAK_PASSWORD : Password should be at least 6 characters",
            ),
        )
        val engine = MockEngine {
            val code = errorQueue.removeFirst()
            respond(
                content = """{"error":{"code":400,"message":"$code"}}""",
                status = HttpStatusCode.BadRequest,
                headers = jsonHeaders,
            )
        }
        val api = FirebaseAuthApi(config = testConfig, httpClient = HttpClient(engine))

        val emailExistsErr = api.signUpWithEmail("a@b.com", "123456").exceptionOrNull()
        assertIs<FirebaseAuthException>(emailExistsErr)
        assertEquals("EMAIL_EXISTS", emailExistsErr.errorCode)
        assertTrue(emailExistsErr.message.contains("already exists", ignoreCase = true))

        val invalidCredsErr = api.signInWithEmail("a@b.com", "wrong").exceptionOrNull()
        assertIs<FirebaseAuthException>(invalidCredsErr)
        assertEquals("INVALID_LOGIN_CREDENTIALS", invalidCredsErr.errorCode)
        assertTrue(invalidCredsErr.message.contains("Invalid email or password", ignoreCase = true))

        val weakPassErr = api.signUpWithEmail("a@b.com", "123").exceptionOrNull()
        assertIs<FirebaseAuthException>(weakPassErr)
        assertEquals("WEAK_PASSWORD", weakPassErr.errorCode)
        assertTrue(weakPassErr.message.contains("at least 6 characters", ignoreCase = true))
    }

    // -------------------------------------------------------------------------
    // 3. FirestoreApi REST payloads, structured fields & round-trip decoding
    // -------------------------------------------------------------------------

    @Test
    fun firestoreApiPortfolioRoundTripAndCatalogSeed() = runTest {
        val storedDocs = mutableMapOf<String, String>()
        val catalogPatches = mutableListOf<String>()

        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val authHeader = request.headers[HttpHeaders.Authorization]

            when {
                path.endsWith("/documents/users/user-42/portfolio/snapshot") && request.method == HttpMethod.Patch -> {
                    assertEquals("Bearer id-token-42", authHeader)
                    val body = request.body.toByteArray().decodeToString()
                    val parsed = json.parseToJsonElement(body).jsonObject
                    // Verify structured Firestore `fields` format
                    val fields = parsed["fields"]?.jsonObject
                    assertNotNull(fields, "Firestore payload must contain top-level `fields`")
                    assertNotNull(fields["cards"]?.jsonObject?.get("arrayValue"))
                    assertNotNull(fields["settings"]?.jsonObject?.get("mapValue"))
                    assertNotNull(fields["updatedAtEpochMs"]?.jsonObject?.get("integerValue"))
                    storedDocs[path] = body
                    respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders)
                }

                path.endsWith("/documents/users/user-42/portfolio/snapshot") && request.method == HttpMethod.Get -> {
                    assertEquals("Bearer id-token-42", authHeader)
                    val existing = storedDocs[path]
                    if (existing == null) {
                        respond(
                            content = """{"error":{"code":404,"status":"NOT_FOUND","message":"Not found"}}""",
                            status = HttpStatusCode.NotFound,
                            headers = jsonHeaders,
                        )
                    } else {
                        respond(content = existing, status = HttpStatusCode.OK, headers = jsonHeaders)
                    }
                }

                path.endsWith("/documents/catalog") && request.method == HttpMethod.Get -> {
                    val docs = storedDocs.filterKeys { it.contains("/documents/catalog/") }
                        .values
                        .map { json.parseToJsonElement(it).jsonObject }
                    val responseObj = buildJsonObject {
                        if (docs.isNotEmpty()) {
                            put("documents", JsonArray(docs))
                        }
                    }
                    respond(
                        content = json.encodeToString(JsonObject.serializer(), responseObj),
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders,
                    )
                }

                path.contains("/documents/catalog/") && request.method == HttpMethod.Patch -> {
                    assertEquals("Bearer admin-token", authHeader)
                    val body = request.body.toByteArray().decodeToString()
                    catalogPatches.add(path)
                    storedDocs[path] = body
                    respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders)
                }

                else -> error("Unexpected Firestore request: ${request.method} ${request.url}")
            }
        }

        val api = FirestoreApi(config = testConfig, httpClient = HttpClient(engine))

        // 1) Fetch missing portfolio -> null
        assertNull(api.fetchPortfolio("user-42", "id-token-42").getOrThrow())

        // 2) Save full complex portfolio -> Fetch -> exact equality
        val snapshot = sampleRichSnapshot()
        api.savePortfolio("user-42", "id-token-42", snapshot).getOrThrow()
        val restored = api.fetchPortfolio("user-42", "id-token-42").getOrThrow()
        assertEquals(snapshot, restored)

        // 3) Seed catalog when empty -> writes both cards
        val catalogCards = listOf(sampleCardTemplate("amex-plat", version = 2026), sampleCardTemplate("chase-csr", version = 2026))
        api.seedCatalogIfEmpty(catalogCards, "admin-token").getOrThrow()
        assertEquals(2, catalogPatches.size)
        assertTrue(catalogPatches.any { it.endsWith("/documents/catalog/amex-plat") })
        assertTrue(catalogPatches.any { it.endsWith("/documents/catalog/chase-csr") })

        // 4) Fetch catalog decodes all cards cleanly
        val fetchedCatalog = api.fetchCatalog().getOrThrow()
        assertEquals(2, fetchedCatalog.size)
        assertEquals(catalogCards.toSet(), fetchedCatalog.toSet())

        // 5) Second seedCatalogIfEmpty is a no-op since /catalog is already populated
        api.seedCatalogIfEmpty(catalogCards, "admin-token").getOrThrow()
        assertEquals(2, catalogPatches.size)
    }

    @Test
    fun firestoreValueCodecHandlesEmptyArraysAndMaps() {
        val raw = buildJsonObject {
            put("emptyList", JsonArray(emptyList()))
            put("emptyMap", JsonObject(emptyMap()))
            put("flag", true)
            put("count", 42L)
            put("amount", 19.95)
            put("label", "Platinum")
        }
        val doc = FirestoreValueCodec.encodeDocument(raw)
        val decoded = FirestoreValueCodec.decodeDocument(doc)
        assertEquals(raw, decoded)
    }

    // -------------------------------------------------------------------------
    // 4. Guest Mode -> CRUD -> Upgrade to Account (Local Fallback + Live Cloud)
    // -------------------------------------------------------------------------

    @Test
    fun guestModeUpgradeToAccountPreservesAllDataAndPushesToFirestore() = runTest {
        val localStore = InMemoryLocalStore()
        var pushedPortfolioUid: String? = null
        var pushedPortfolioBody: String? = null

        val engine = MockEngine { request ->
            val url = request.url.toString()
            when {
                url.contains("/accounts:signUp") -> respond(
                    content = """
                        {
                          "localId": "firebase-uid-999",
                          "email": "pro@recoup.app",
                          "idToken": "live-jwt-999",
                          "refreshToken": "live-ref-999",
                          "expiresIn": "3600"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )

                url.contains("/documents/users/firebase-uid-999/portfolio/snapshot") && request.method == HttpMethod.Patch -> {
                    pushedPortfolioUid = "firebase-uid-999"
                    pushedPortfolioBody = request.body.toByteArray().decodeToString()
                    respond(content = pushedPortfolioBody!!, status = HttpStatusCode.OK, headers = jsonHeaders)
                }

                else -> error("Unexpected request: ${request.method} $url")
            }
        }

        val httpClient = HttpClient(engine)
        val authApi = FirebaseAuthApi(config = testConfig, httpClient = httpClient)
        val firestoreApi = FirestoreApi(config = testConfig, httpClient = httpClient)

        var fakeNow = 1_700_000_000_000L
        val portfolioRepo = PortfolioRepository(
            localStore = localStore,
            firestoreApi = firestoreApi,
            clock = { ++fakeNow },
        )
        val authRepo = AuthRepository(
            localStore = localStore,
            firebaseAuthApi = authApi,
        )

        // Step 1: Enter Guest Mode
        assertFalse(authRepo.isLocalFallback)
        val guest = authRepo.enterGuestMode()
        assertEquals(AuthRepository.GUEST_UID, guest.uid)
        assertTrue(guest.isGuest)
        assertIs<AuthState.Guest>(authRepo.authState.value)

        portfolioRepo.loadForUser(guest).getOrThrow()

        // Step 2: Populate guest portfolio with cards, redemptions, profiles, overrides, custom benefits & settings
        val p2 = portfolioRepo.addCardholderProfile("Player 2")
        portfolioRepo.renameCardholderProfile(p2.id, "Partner (P2)")

        val platCard = UserCard(
            id = "card-plat",
            templateId = "amex-plat",
            customName = "My Platinum",
            issuer = "American Express",
            cardholderId = PortfolioRepository.DEFAULT_CARDHOLDER_ID,
            baseAnnualFee = 895.0,
            retentionOfferCredit = 150.0,
            anniversaryMonth = 4,
            anniversaryDay = 10,
        )
        val csrCard = UserCard(
            id = "card-csr",
            templateId = "chase-csr",
            customName = "Partner CSR",
            issuer = "Chase",
            cardholderId = p2.id,
            baseAnnualFee = 795.0,
            anniversaryMonth = 8,
            anniversaryDay = 20,
        )
        portfolioRepo.addCards(listOf(platCard, csrCard))
        portfolioRepo.recordRedemption("card-plat", "uber-cash", "2026-12", 15.0, "2026-12-03", "First ride")
        portfolioRepo.recordRedemption("card-plat", "uber-cash", "2026-12", 35.0, "2026-12-10", "Full Dec credit")
        portfolioRepo.recordRedemption("card-csr", "travel-credit", "ANN-2026-08-20", 180.0, "2026-09-01", "Flight")
        portfolioRepo.toggleEnrolled("card-plat", "uber-cash", true)
        portfolioRepo.updateBenefitOverride(
            userCardId = "card-plat",
            benefitId = "saks-credit",
            override = BenefitOverride(
                customFaceValue = 50.0,
                personalValuationOverride = 25.0,
                personalNotes = "Gift cards in store",
                isEnrolled = true,
                isHidden = false,
            ),
        )
        val customPerk = BenefitTemplate(
            id = "custom-corp-discount",
            title = "Corporate Advantage Credit",
            shortSummary = "$150 annual corporate credit",
            category = BenefitCategory.OTHER,
            cadence = BenefitCadence.CalendarYear(150.0),
        )
        portfolioRepo.addCustomBenefit("card-plat", customPerk)
        val customSettings = RecoupmentSettings(
            windowMode = RecoupmentWindowMode.CALENDAR_YEAR,
            amortizeMultiYearCredits = false,
            themeMode = ThemeMode.LIGHT,
        )
        portfolioRepo.updateSettings(customSettings)
        portfolioRepo.setOnboardingCompleted(true)

        val snapshotBeforeUpgrade = portfolioRepo.snapshot.value
        assertEquals(2, snapshotBeforeUpgrade.cards.size)
        assertEquals(2, snapshotBeforeUpgrade.redemptions.size)
        assertEquals(2, snapshotBeforeUpgrade.cardholders.size)
        assertEquals(customSettings, snapshotBeforeUpgrade.settings)
        assertTrue(portfolioRepo.onboardingCompleted.value)

        // Step 3: Upgrade Guest -> Real Firebase Account
        val upgraded = authRepo.upgradeGuestToAccount(
            email = "pro@recoup.app",
            password = "strongPassword1",
            displayName = "Pro Traveler",
            portfolioRepository = portfolioRepo,
        ).getOrThrow()

        assertEquals("firebase-uid-999", upgraded.uid)
        assertEquals("pro@recoup.app", upgraded.email)
        assertEquals("Pro Traveler", upgraded.displayName)
        assertFalse(upgraded.isGuest)
        assertIs<AuthState.Authenticated>(authRepo.authState.value)

        // Step 4: Verify 100% of guest data preserved in repository AND pushed to Firestore!
        val migrated = portfolioRepo.snapshot.value
        assertEquals("firebase-uid-999", portfolioRepo.activeUid.value)
        assertEquals(snapshotBeforeUpgrade.cards, migrated.cards)
        assertEquals(snapshotBeforeUpgrade.redemptions, migrated.redemptions)
        assertEquals(snapshotBeforeUpgrade.cardholders, migrated.cardholders)
        assertEquals(snapshotBeforeUpgrade.settings, migrated.settings)
        assertTrue(portfolioRepo.onboardingCompleted.value)

        assertEquals("firebase-uid-999", pushedPortfolioUid)
        assertNotNull(pushedPortfolioBody)
        val decodedPushed = json.decodeFromJsonElement(
            PortfolioSnapshot.serializer(),
            FirestoreValueCodec.decodeDocument(json.parseToJsonElement(pushedPortfolioBody!!).jsonObject),
        )
        assertEquals(migrated, decodedPushed)

        // Guest local storage should be cleaned up after migration
        assertNull(localStore.getString(PortfolioRepository.portfolioKey(AuthRepository.GUEST_UID)))
    }

    @Test
    fun localFallbackAuthFlowAndGuestMigrationWithoutFirebaseConfig() = runTest {
        val localStore = InMemoryLocalStore()
        val authRepo = AuthRepository(localStore = localStore)
        val portfolioRepo = PortfolioRepository(localStore = localStore)

        assertTrue(authRepo.isLocalFallback)

        // Guest mode + data
        val guest = authRepo.enterGuestMode()
        portfolioRepo.loadForUser(guest)
        portfolioRepo.addCard(
            UserCard(
                id = "c1",
                customName = "Amex Gold",
                issuer = "American Express",
                cardholderId = "p1",
                baseAnnualFee = 325.0,
                anniversaryMonth = 1,
                anniversaryDay = 15,
            ),
        )
        portfolioRepo.recordRedemption("c1", "dining-credit", "2026-12", 10.0, "2026-12-05")

        // Upgrade guest in local fallback mode
        val user = authRepo.upgradeGuestToAccount(
            email = "qa@recoup.app",
            password = "password123",
            displayName = "QA Tester",
            portfolioRepository = portfolioRepo,
        ).getOrThrow()
        assertFalse(user.isGuest)
        assertTrue(user.uid.startsWith("local-"))
        assertEquals(1, portfolioRepo.snapshot.value.cards.size)
        assertEquals(1, portfolioRepo.snapshot.value.redemptions.size)

        // Duplicate sign-up should fail cleanly
        val dup = authRepo.signUpWithEmail("qa@recoup.app", "password123")
        assertTrue(dup.isFailure)
        assertEquals("EMAIL_EXISTS", (dup.exceptionOrNull() as FirebaseAuthException).errorCode)

        // Sign out & test wrong password
        authRepo.signOut()
        assertIs<AuthState.Unauthenticated>(authRepo.authState.value)
        assertTrue(authRepo.signInWithEmail("qa@recoup.app", "wrongpass").isFailure)

        // Sign back in with correct password
        val signedIn = authRepo.signInWithEmail("qa@recoup.app", "password123").getOrThrow()
        assertEquals(user.uid, signedIn.uid)

        // Session restore across a brand-new AuthRepository instance
        val restoredAuthRepo = AuthRepository(localStore = localStore)
        val restoredState = restoredAuthRepo.restoreSession()
        assertIs<AuthState.Authenticated>(restoredState)
        assertEquals(user.uid, restoredState.user.uid)

        // Demo Google Sign-In works in unconfigured mode
        val googleDemo = restoredAuthRepo.signInWithGoogle(
            demoEmail = "demo@gmail.com",
            demoDisplayName = "Demo Google",
        ).getOrThrow()
        assertFalse(googleDemo.isGuest)
        assertEquals("demo@gmail.com", googleDemo.email)
    }

    // -------------------------------------------------------------------------
    // 5. Offline persistence across re-instantiation & full CRUD edge cases
    // -------------------------------------------------------------------------

    @Test
    fun offlinePersistenceAndCrudEdgeCasesAcrossReinstantiation() = runTest {
        val localStore = InMemoryLocalStore()
        val user = AuthUser(uid = "offline-user-1", email = "off@example.com", isGuest = false)

        val repo1 = PortfolioRepository(localStore = localStore)
        repo1.loadForUser(user).getOrThrow()

        val p2 = repo1.addCardholderProfile("Spouse")
        val card1 = UserCard(
            id = "card-1",
            templateId = "amex-plat",
            customName = "Platinum",
            issuer = "American Express",
            cardholderId = p2.id,
            baseAnnualFee = 895.0,
            anniversaryMonth = 5,
            anniversaryDay = 1,
        )
        repo1.addCard(card1)

        // Update card
        repo1.updateCard(card1.copy(authorizedUserFee = 195.0))
        assertEquals(195.0, repo1.snapshot.value.cards.single().authorizedUserFee)

        // Record partial redemption, update to full, then zero out to remove
        repo1.recordRedemption("card-1", "uber", "2026-11", 5.0, "2026-11-02", "partial")
        assertEquals(5.0, repo1.snapshot.value.redemptions.single().amountUsed)
        repo1.recordRedemption("card-1", "uber", "2026-11", 0.0, "2026-11-03")
        assertTrue(repo1.snapshot.value.redemptions.isEmpty())

        // Record another redemption that persists
        repo1.recordRedemption("card-1", "saks", "2026-H2", 50.0, "2026-11-15", "jacket")

        // Hide benefit via updateBenefitOverride syncs hiddenBenefitIds
        repo1.updateBenefitOverride("card-1", "equinox", BenefitOverride(isHidden = true, personalNotes = "Don't use"))
        assertTrue("equinox" in repo1.snapshot.value.cards.single().hiddenBenefitIds)

        // Add, update, and delete custom benefit
        val custom = BenefitTemplate(
            id = "custom-1",
            title = "Custom Perk",
            shortSummary = "$50 credit",
            category = BenefitCategory.SHOPPING,
            cadence = BenefitCadence.CalendarYear(50.0),
        )
        repo1.addCustomBenefit("card-1", custom)
        repo1.updateCustomBenefit("card-1", custom.copy(title = "Updated Perk"))
        assertEquals("Updated Perk", repo1.snapshot.value.cards.single().customBenefits.single().title)
        repo1.recordRedemption("card-1", "custom-1", "2026", 25.0, "2026-11-20")
        repo1.deleteCustomBenefit("card-1", "custom-1")
        assertTrue(repo1.snapshot.value.cards.single().customBenefits.isEmpty())
        assertTrue(repo1.snapshot.value.redemptions.none { it.benefitId == "custom-1" })

        // Removing cardholder p2 reassigns card-1 back to default p1
        repo1.removeCardholderProfile(p2.id)
        assertEquals(1, repo1.snapshot.value.cardholders.size)
        assertEquals(PortfolioRepository.DEFAULT_CARDHOLDER_ID, repo1.snapshot.value.cards.single().cardholderId)

        // Cannot remove the last remaining cardholder profile
        repo1.removeCardholderProfile(PortfolioRepository.DEFAULT_CARDHOLDER_ID)
        assertEquals(1, repo1.snapshot.value.cardholders.size)

        repo1.setOnboardingCompleted(true)
        val expectedSnapshot = repo1.snapshot.value

        // Re-instantiate repository from scratch using same localStore
        val repo2 = PortfolioRepository(localStore = localStore)
        repo2.loadForUser(user).getOrThrow()
        assertEquals(expectedSnapshot, repo2.snapshot.value)
        assertTrue(repo2.onboardingCompleted.value)

        // Delete a single redemption by id
        repo2.recordRedemption("card-1", "extra", "2026-Q4", 20.0, "2026-11-25")
        val extraId = repo2.snapshot.value.redemptions.first { it.benefitId == "extra" }.id
        repo2.deleteRedemption(extraId)
        assertTrue(repo2.snapshot.value.redemptions.none { it.id == extraId })

        // Removing card also cleans up its remaining redemptions
        repo2.removeCard("card-1")
        assertTrue(repo2.snapshot.value.cards.isEmpty())
        assertTrue(repo2.snapshot.value.redemptions.isEmpty())
    }

    // -------------------------------------------------------------------------
    // 6. CatalogRepository bundled fallback, cloud refresh & caching
    // -------------------------------------------------------------------------

    @Test
    fun catalogRepositoryLoadsBundledRefreshesCloudAndCaches() = runTest {
        val localStore = InMemoryLocalStore()
        val bundledV1 = listOf(
            sampleCardTemplate("amex-plat", annualFee = 695.0, version = 1),
            sampleCardTemplate("chase-csr", annualFee = 550.0, version = 1),
        )
        val cloudV2Card = sampleCardTemplate("amex-plat", annualFee = 895.0, version = 2)
        val cloudDoc = FirestoreValueCodec.encodeDocument(
            json.encodeToJsonElement(CardTemplate.serializer(), cloudV2Card).jsonObject,
        )

        val engine = MockEngine { request ->
            assertTrue(request.url.encodedPath.endsWith("/documents/catalog"))
            val listResponse = buildJsonObject {
                put("documents", JsonArray(listOf(cloudDoc)))
            }
            respond(
                content = json.encodeToString(JsonObject.serializer(), listResponse),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }

        val firestoreApi = FirestoreApi(config = testConfig, httpClient = HttpClient(engine))
        val catalogRepo = CatalogRepository(
            bundledCatalog = { bundledV1 },
            localStore = localStore,
            firestoreApi = firestoreApi,
        )

        // Immediately has bundled v1 cards
        assertEquals(2, catalogRepo.cards.value.size)
        assertEquals(695.0, catalogRepo.findTemplate("amex-plat")?.annualFee)

        // Refresh from cloud upgrades amex-plat to v2 ($895) while preserving chase-csr
        catalogRepo.refreshFromCloud().getOrThrow()
        assertEquals(895.0, catalogRepo.findTemplate("amex-plat")?.annualFee)
        assertEquals(550.0, catalogRepo.findTemplate("chase-csr")?.annualFee)

        // Re-instantiating CatalogRepository offline preserves cached v2 card!
        val offlineCatalogRepo = CatalogRepository(
            bundledCatalog = { bundledV1 },
            localStore = localStore,
            firestoreApi = null,
        )
        assertEquals(895.0, offlineCatalogRepo.findTemplate("amex-plat")?.annualFee)
        assertEquals(2, offlineCatalogRepo.templatesById().size)
    }

    // -------------------------------------------------------------------------
    // Test fixtures
    // -------------------------------------------------------------------------

    private fun sampleCardTemplate(
        id: String,
        annualFee: Double = 895.0,
        version: Int = 2026,
    ): CardTemplate = CardTemplate(
        id = id,
        name = if (id == "amex-plat") "American Express Platinum" else "Chase Sapphire Reserve",
        issuer = if (id == "amex-plat") "American Express" else "Chase",
        annualFee = annualFee,
        defaultAuFee = 195.0,
        accentColorHex = "#E2E8F0",
        secondaryColorHex = "#64748B",
        cardFinish = CardFinish.PLATINUM,
        benefits = listOf(
            BenefitTemplate(
                id = "$id-uber",
                title = "Uber Cash",
                shortSummary = "$15/mo + $20 bonus in Dec",
                category = BenefitCategory.TRAVEL,
                cadence = BenefitCadence.Monthly(amount = 15.0, decemberAmountOverride = 35.0),
                enrollmentRequired = true,
                howToTriggerSteps = listOf("Add card to Uber wallet"),
                qualifyingMerchants = listOf("Uber", "Uber Eats"),
                finePrintGotchas = listOf("Expires end of month"),
                officialTermsUrl = "https://example.com/terms",
                enrollmentUrl = "https://example.com/enroll",
            ),
            BenefitTemplate(
                id = "$id-lounge",
                title = "Lounge Access",
                shortSummary = "Airport lounges worldwide",
                category = BenefitCategory.LOUNGE,
                cadence = BenefitCadence.Ongoing,
                isNonDollarPerk = true,
            ),
        ),
        catalogVersion = version,
    )

    private fun sampleRichSnapshot(): PortfolioSnapshot = PortfolioSnapshot(
        cardholders = listOf(
            CardholderProfile(id = "p1", name = "Me", isDefault = true),
            CardholderProfile(id = "p2", name = "Partner", isDefault = false),
        ),
        cards = listOf(
            UserCard(
                id = "card-plat-1",
                templateId = "amex-plat",
                customName = "My Platinum",
                issuer = "American Express",
                cardholderId = "p1",
                baseAnnualFee = 895.0,
                authorizedUserFee = 195.0,
                retentionOfferCredit = 100.0,
                anniversaryMonth = 3,
                anniversaryDay = 15,
                accentColorHex = "#E2E8F0",
                secondaryColorHex = "#94A3B8",
                cardFinish = CardFinish.PLATINUM,
                hiddenBenefitIds = setOf("equinox"),
                customBenefits = listOf(
                    BenefitTemplate(
                        id = "custom-ge",
                        title = "Global Entry",
                        shortSummary = "$120 every 4 years",
                        category = BenefitCategory.TRAVEL,
                        cadence = BenefitCadence.MultiYear(120.0, 4),
                    ),
                ),
                benefitOverrides = mapOf(
                    "amex-plat-uber" to BenefitOverride(
                        customFaceValue = 200.0,
                        personalValuationOverride = 165.0,
                        personalNotes = "Use for pickup orders",
                        isEnrolled = true,
                        isHidden = false,
                    ),
                ),
                addedAtEpochMs = 1_700_000_000_000L,
            ),
        ),
        redemptions = listOf(
            RedemptionRecord(
                id = "card-plat-1_amex-plat-uber_2026-12",
                userCardId = "card-plat-1",
                benefitId = "amex-plat-uber",
                periodKey = "2026-12",
                amountUsed = 35.0,
                usedAtIsoDate = "2026-12-08",
                note = "Airport Uber",
            ),
        ),
        settings = RecoupmentSettings(
            windowMode = RecoupmentWindowMode.ANNIVERSARY_YEAR,
            amortizeMultiYearCredits = true,
            themeMode = ThemeMode.DARK,
        ),
        updatedAtEpochMs = 1_700_000_123_456L,
    )
}
