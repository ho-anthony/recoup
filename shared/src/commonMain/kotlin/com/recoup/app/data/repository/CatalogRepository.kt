package com.recoup.app.data.repository

import com.recoup.app.data.firebase.FirestoreApi
import com.recoup.app.data.firebase.RecoupFirebaseJson
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.platform.PlatformLocalStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Provides the curated credit card catalog with instant bundled/cached startup and optional
 * live cloud synchronization via Cloud Firestore (`/catalog`).
 *
 * Accepts a [bundledCatalog] provider so catalog data stays decoupled from the data layer.
 */
class CatalogRepository(
    private val bundledCatalog: () -> List<CardTemplate>,
    private val localStore: PlatformLocalStore,
    private val firestoreApi: FirestoreApi? = null,
    private val json: Json = RecoupFirebaseJson,
) {
    private val _cards = MutableStateFlow(loadInitialCatalog())
    val cards: StateFlow<List<CardTemplate>> = _cards.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    /**
     * Looks up a [CardTemplate] by its [templateId] in the current catalog state.
     */
    fun findTemplate(templateId: String?): CardTemplate? =
        if (templateId == null) null else _cards.value.firstOrNull { it.id == templateId }

    /**
     * Convenience map of `templateId -> CardTemplate` for the recoupment calculator engine.
     */
    fun templatesById(): Map<String, CardTemplate> =
        _cards.value.associateBy { it.id }

    /**
     * Refreshes card templates from Cloud Firestore `/catalog` when configured, merging any
     * newer cloud templates with the bundled fallback and caching the result locally.
     */
    suspend fun refreshFromCloud(idToken: String? = null): Result<List<CardTemplate>> {
        if (firestoreApi == null || !firestoreApi.config.isConfigured) {
            return Result.success(_cards.value)
        }
        _isRefreshing.value = true
        return try {
            val remoteResult = firestoreApi.fetchCatalog(idToken)
            remoteResult.fold(
                onSuccess = { remoteCards ->
                    val merged = if (remoteCards.isEmpty()) {
                        _cards.value
                    } else {
                        mergeCatalogs(
                            base = bundledCatalog(),
                            overlay = remoteCards,
                            preferOverlayOnEqualVersion = true,
                        ).also { saveCachedCatalog(it) }
                    }
                    _cards.value = merged
                    _lastError.value = null
                    Result.success(merged)
                },
                onFailure = { error ->
                    _lastError.value = error.message
                    Result.failure(error)
                },
            )
        } finally {
            _isRefreshing.value = false
        }
    }

    /**
     * Seeds the bundled catalog into Cloud Firestore `/catalog/{cardId}` if the collection is empty.
     */
    suspend fun seedCatalogToFirestore(idToken: String): Result<Unit> {
        if (firestoreApi == null || !firestoreApi.config.isConfigured) {
            return Result.failure(
                IllegalStateException("Firebase is not configured. Provide apiKey and projectId to seed catalog."),
            )
        }
        val bundled = bundledCatalog()
        return firestoreApi.seedCatalogIfEmpty(bundled, idToken)
    }

    /**
     * Clears any cached cloud catalog and restores the bundled fallback immediately.
     */
    fun clearCache() {
        localStore.remove(KEY_CACHED_CATALOG)
        _cards.value = bundledCatalog()
    }

    private fun loadInitialCatalog(): List<CardTemplate> {
        val bundled = bundledCatalog()
        val cached = readCachedCatalog()
        if (cached.isEmpty()) {
            return bundled
        }
        return mergeCatalogs(
            base = bundled,
            overlay = cached,
            preferOverlayOnEqualVersion = false,
        )
    }

    private fun mergeCatalogs(
        base: List<CardTemplate>,
        overlay: List<CardTemplate>,
        preferOverlayOnEqualVersion: Boolean,
    ): List<CardTemplate> {
        val resultById = LinkedHashMap<String, CardTemplate>()
        for (card in base) {
            resultById[card.id] = card
        }
        for (candidate in overlay) {
            val existing = resultById[candidate.id]
            val shouldUseCandidate = when {
                existing == null -> true
                candidate.catalogVersion > existing.catalogVersion -> true
                candidate.catalogVersion == existing.catalogVersion -> preferOverlayOnEqualVersion
                else -> false
            }
            if (shouldUseCandidate) {
                resultById[candidate.id] = candidate
            }
        }
        return resultById.values.toList()
    }

    private fun readCachedCatalog(): List<CardTemplate> {
        val raw = localStore.getString(KEY_CACHED_CATALOG) ?: return emptyList()
        return try {
            json.decodeFromString(cardListSerializer, raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCachedCatalog(cards: List<CardTemplate>) {
        localStore.putString(KEY_CACHED_CATALOG, json.encodeToString(cardListSerializer, cards))
    }

    companion object {
        private const val KEY_CACHED_CATALOG: String = "recoup.catalog.cached"
        private val cardListSerializer = ListSerializer(CardTemplate.serializer())
    }
}
