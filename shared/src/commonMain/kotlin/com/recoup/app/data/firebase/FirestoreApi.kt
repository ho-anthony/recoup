package com.recoup.app.data.firebase

import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.PortfolioSnapshot
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Exception thrown (wrapped in [Result.failure]) when Cloud Firestore REST API returns an error.
 */
class FirestoreException(
    val status: String,
    override val message: String,
    val httpStatusCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Lossless bidirectional codec between standard kotlinx.serialization [JsonObject]/[JsonElement]
 * trees and Cloud Firestore REST v1 document `fields` / `Value` JSON structures
 * (`stringValue`, `integerValue`, `doubleValue`, `booleanValue`, `nullValue`, `arrayValue`, `mapValue`).
 */
object FirestoreValueCodec {

    fun encodeDocument(jsonObject: JsonObject): JsonObject = buildJsonObject {
        put(
            "fields",
            buildJsonObject {
                jsonObject.forEach { (key, value) ->
                    put(key, encodeValue(value))
                }
            },
        )
    }

    fun decodeDocument(documentObject: JsonObject): JsonObject {
        val fields = documentObject["fields"]?.jsonObject ?: return JsonObject(emptyMap())
        return JsonObject(fields.mapValues { (_, firestoreVal) -> decodeValue(firestoreVal.jsonObject) })
    }

    fun encodeValue(element: JsonElement): JsonObject = when (element) {
        is JsonNull -> buildJsonObject {
            put("nullValue", JsonNull)
        }

        is JsonPrimitive -> when {
            element.isString -> buildJsonObject {
                put("stringValue", element.content)
            }

            element.booleanOrNull != null -> buildJsonObject {
                put("booleanValue", element.booleanOrNull!!)
            }

            element.longOrNull != null -> buildJsonObject {
                put("integerValue", element.longOrNull!!.toString())
            }

            element.doubleOrNull != null -> buildJsonObject {
                put("doubleValue", element.doubleOrNull!!)
            }

            else -> buildJsonObject {
                put("stringValue", element.content)
            }
        }

        is JsonArray -> buildJsonObject {
            put(
                "arrayValue",
                buildJsonObject {
                    if (element.isNotEmpty()) {
                        put("values", JsonArray(element.map { encodeValue(it) }))
                    }
                },
            )
        }

        is JsonObject -> buildJsonObject {
            put(
                "mapValue",
                buildJsonObject {
                    if (element.isNotEmpty()) {
                        put(
                            "fields",
                            buildJsonObject {
                                element.forEach { (k, v) ->
                                    put(k, encodeValue(v))
                                }
                            },
                        )
                    }
                },
            )
        }
    }

    fun decodeValue(valueObject: JsonObject): JsonElement = when {
        "nullValue" in valueObject -> JsonNull
        "stringValue" in valueObject -> JsonPrimitive(valueObject.getValue("stringValue").jsonPrimitive.content)
        "booleanValue" in valueObject -> JsonPrimitive(
            valueObject.getValue("booleanValue").jsonPrimitive.booleanOrNull
                ?: valueObject.getValue("booleanValue").jsonPrimitive.content.toBooleanStrictOrNull()
                ?: false,
        )
        "integerValue" in valueObject -> {
            val raw = valueObject.getValue("integerValue").jsonPrimitive.content
            raw.toLongOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(raw)
        }
        "doubleValue" in valueObject -> {
            val prim = valueObject.getValue("doubleValue").jsonPrimitive
            val number = prim.doubleOrNull ?: prim.content.toDoubleOrNull()
            if (number != null) JsonPrimitive(number) else JsonPrimitive(prim.content)
        }
        "timestampValue" in valueObject -> JsonPrimitive(valueObject.getValue("timestampValue").jsonPrimitive.content)
        "arrayValue" in valueObject -> {
            val arrayObj = valueObject.getValue("arrayValue").jsonObject
            val values = arrayObj["values"]?.jsonArray.orEmpty()
            JsonArray(values.map { decodeValue(it.jsonObject) })
        }
        "mapValue" in valueObject -> {
            val mapObj = valueObject.getValue("mapValue").jsonObject
            val fields = mapObj["fields"]?.jsonObject.orEmpty()
            JsonObject(fields.mapValues { (_, nested) -> decodeValue(nested.jsonObject) })
        }
        else -> JsonNull
    }
}

/**
 * Cross-platform Cloud Firestore REST v1 client for user portfolio snapshots (`/users/{uid}/portfolio/snapshot`)
 * and the card catalog (`/catalog/{cardId}`).
 */
class FirestoreApi(
    val config: FirebaseConfig,
    private val httpClient: HttpClient = createFirebaseHttpClient(),
    private val json: Json = RecoupFirebaseJson,
) {

    /**
     * Fetches the user's [PortfolioSnapshot] from `/users/{uid}/portfolio/snapshot`.
     * Returns `Result.success(null)` if the document does not exist yet (HTTP 404).
     */
    suspend fun fetchPortfolio(uid: String, idToken: String): Result<PortfolioSnapshot?> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val url = portfolioDocumentUrl(uid)
        return try {
            val response = httpClient.get(url) {
                applyBearerToken(idToken)
            }
            if (response.status == HttpStatusCode.NotFound) {
                return Result.success(null)
            }
            val rawBody = response.bodyAsText()
            if (!response.status.isSuccess()) {
                return Result.failure(parseFirestoreError(rawBody, response.status.value))
            }
            val documentJson = json.parseToJsonElement(rawBody).jsonObject
            val decodedJson = FirestoreValueCodec.decodeDocument(documentJson)
            val snapshot = json.decodeFromJsonElement(PortfolioSnapshot.serializer(), decodedJson)
            Result.success(snapshot)
        } catch (e: FirestoreException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                FirestoreException(
                    status = "CLIENT_ERROR",
                    message = "Failed to fetch portfolio from cloud: ${e.message ?: "unknown error"}",
                    cause = e,
                ),
            )
        }
    }

    /**
     * Writes (creates or replaces) the user's [PortfolioSnapshot] at `/users/{uid}/portfolio/snapshot`.
     */
    suspend fun savePortfolio(
        uid: String,
        idToken: String,
        snapshot: PortfolioSnapshot,
    ): Result<Unit> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val url = portfolioDocumentUrl(uid)
        return try {
            val snapshotJson = json.encodeToJsonElement(PortfolioSnapshot.serializer(), snapshot).jsonObject
            val firestoreDoc = FirestoreValueCodec.encodeDocument(snapshotJson)
            val response: HttpResponse = httpClient.patch(url) {
                applyBearerToken(idToken)
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonObject.serializer(), firestoreDoc))
            }
            if (response.status.isSuccess()) {
                Result.success(Unit)
            } else {
                Result.failure(parseFirestoreError(response.bodyAsText(), response.status.value))
            }
        } catch (e: FirestoreException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                FirestoreException(
                    status = "CLIENT_ERROR",
                    message = "Failed to save portfolio to cloud: ${e.message ?: "unknown error"}",
                    cause = e,
                ),
            )
        }
    }

    /**
     * Lists all [CardTemplate] documents from the `/catalog` collection.
     */
    suspend fun fetchCatalog(idToken: String? = null): Result<List<CardTemplate>> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val url = "${config.firestoreDocumentsBaseUrl}/catalog?pageSize=200"
        return try {
            val response = httpClient.get(url) {
                applyBearerToken(idToken)
            }
            if (response.status == HttpStatusCode.NotFound) {
                return Result.success(emptyList())
            }
            val rawBody = response.bodyAsText()
            if (!response.status.isSuccess()) {
                return Result.failure(parseFirestoreError(rawBody, response.status.value))
            }
            val root = json.parseToJsonElement(rawBody).jsonObject
            val documents = root["documents"]?.jsonArray.orEmpty()
            val cards = documents.map { docElement ->
                val decoded = FirestoreValueCodec.decodeDocument(docElement.jsonObject)
                json.decodeFromJsonElement(CardTemplate.serializer(), decoded)
            }
            Result.success(cards)
        } catch (e: FirestoreException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                FirestoreException(
                    status = "CLIENT_ERROR",
                    message = "Failed to fetch catalog from cloud: ${e.message ?: "unknown error"}",
                    cause = e,
                ),
            )
        }
    }

    /**
     * Writes [cards] into `/catalog/{cardId}` if the `/catalog` collection is currently empty.
     */
    suspend fun seedCatalogIfEmpty(
        cards: List<CardTemplate>,
        idToken: String,
    ): Result<Unit> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val existingResult = fetchCatalog(idToken)
        val existing = existingResult.getOrElse { return Result.failure(it) }
        if (existing.isNotEmpty()) {
            return Result.success(Unit)
        }
        for (card in cards) {
            val writeResult = upsertCatalogCard(card, idToken)
            if (writeResult.isFailure) {
                return writeResult
            }
        }
        return Result.success(Unit)
    }

    /**
     * Creates or updates a single [CardTemplate] document at `/catalog/{cardId}`.
     */
    suspend fun upsertCatalogCard(
        card: CardTemplate,
        idToken: String,
    ): Result<Unit> {
        if (!config.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val url = catalogCardDocumentUrl(card.id)
        return try {
            val cardJson = json.encodeToJsonElement(CardTemplate.serializer(), card).jsonObject
            val firestoreDoc = FirestoreValueCodec.encodeDocument(cardJson)
            val response = httpClient.patch(url) {
                applyBearerToken(idToken)
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonObject.serializer(), firestoreDoc))
            }
            if (response.status.isSuccess()) {
                Result.success(Unit)
            } else {
                Result.failure(parseFirestoreError(response.bodyAsText(), response.status.value))
            }
        } catch (e: FirestoreException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                FirestoreException(
                    status = "CLIENT_ERROR",
                    message = "Failed to write catalog card '${card.id}': ${e.message ?: "unknown error"}",
                    cause = e,
                ),
            )
        }
    }

    internal fun portfolioDocumentUrl(uid: String): String =
        "${config.firestoreDocumentsBaseUrl}/users/${uid.encodeURLPathPart()}/portfolio/snapshot"

    internal fun catalogCardDocumentUrl(cardId: String): String =
        "${config.firestoreDocumentsBaseUrl}/catalog/${cardId.encodeURLPathPart()}"

    private fun io.ktor.client.request.HttpRequestBuilder.applyBearerToken(idToken: String?) {
        if (!idToken.isNullOrBlank()) {
            header(HttpHeaders.Authorization, "Bearer $idToken")
        }
    }

    private fun parseFirestoreError(rawBody: String, statusCode: Int): FirestoreException {
        return try {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val errObj = root["error"]?.jsonObject
            val status = errObj?.get("status")?.jsonPrimitive?.content ?: "HTTP_$statusCode"
            val msg = errObj?.get("message")?.jsonPrimitive?.content ?: "Firestore request failed ($statusCode)."
            FirestoreException(status = status, message = msg, httpStatusCode = statusCode)
        } catch (_: Exception) {
            FirestoreException(
                status = "HTTP_$statusCode",
                message = "Firestore request failed with HTTP $statusCode.",
                httpStatusCode = statusCode,
            )
        }
    }

    private fun unconfiguredError(): FirestoreException = FirestoreException(
        status = "NOT_CONFIGURED",
        message = "Firebase is not configured. Provide a valid apiKey and projectId.",
    )
}
