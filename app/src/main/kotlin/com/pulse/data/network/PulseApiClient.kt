package com.pulse.data.network

import com.pulse.domain.engine.SyncSnapshot
import com.pulse.domain.model.PlanManifest
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

@Serializable
data class MedofastStatusResponse(
    val connected: Boolean = false,
    val data: MedofastPayload? = null,
)

@Serializable
data class MedofastPayload(
    val pushedAt: Long = 0L,
    val latestPercentile: Double? = null,
    val latestScore: Double? = null,
    val examTitle: String? = null,
)

sealed interface StatePutResult {
    data class Success(val rev: Int, val updatedAt: Long) : StatePutResult
    data class Conflict(val serverRev: Int, val rawState: JsonObject, val snapshot: SyncSnapshot) : StatePutResult
    data object Unauthorized : StatePutResult
}

data class StateGetResult(
    val rev: Int,
    val updatedAt: Long,
    val rawState: JsonObject,
    val snapshot: SyncSnapshot,
)

class PulseApiClient(engine: HttpClientEngine) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val client = HttpClient(engine) {
        install(ContentNegotiation) {
            json(json)
        }
    }

    suspend fun login(baseUrl: String, password: String): String? {
        val response: HttpResponse = client.post("$baseUrl/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("password", kotlinx.serialization.json.JsonPrimitive(password)) })
        }
        if (response.status != HttpStatusCode.OK) return null
        val setCookie = response.headers[HttpHeaders.SetCookie] ?: return null
        return setCookie.substringBefore(";")
    }

    suspend fun getPlan(baseUrl: String, cookie: String): PlanManifest? {
        val response = client.get("$baseUrl/api/plan") {
            header(HttpHeaders.Cookie, cookie)
        }
        if (response.status != HttpStatusCode.OK) return null
        val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val planEl = root["plan"] ?: return null
        if (planEl.toString() == "null") return null
        return json.decodeFromJsonElement<PlanManifest>(planEl)
    }

    suspend fun getState(baseUrl: String, cookie: String): StateGetResult? {
        val response = client.get("$baseUrl/api/state") {
            header(HttpHeaders.Cookie, cookie)
        }
        if (response.status != HttpStatusCode.OK) return null
        val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val rev = root["rev"]?.jsonPrimitive?.intOrNull ?: 0
        val updatedAt = root["updatedAt"]?.jsonPrimitive?.longOrNull ?: 0L
        val rawState = (root["state"] as? JsonObject) ?: buildJsonObject {}
        val snapshot = extractMobileSnapshot(rawState)
        return StateGetResult(rev, updatedAt, rawState, snapshot)
    }

    suspend fun putState(
        baseUrl: String,
        cookie: String,
        baseRev: Int,
        existingRawState: JsonObject,
        snapshot: SyncSnapshot,
    ): StatePutResult {
        // Preserve unknown top-level keys from web state while updating `mobile` namespace
        val mergedState = buildJsonObject {
            for ((k, v) in existingRawState) {
                if (k != "mobile") put(k, v)
            }
            put("mobile", json.encodeToJsonElement(snapshot))
        }
        val body = buildJsonObject {
            put("baseRev", kotlinx.serialization.json.JsonPrimitive(baseRev))
            put("state", mergedState)
        }
        val response = client.put("$baseUrl/api/state") {
            header(HttpHeaders.Cookie, cookie)
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        return when (response.status) {
            HttpStatusCode.OK -> {
                val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
                StatePutResult.Success(
                    rev = root["rev"]?.jsonPrimitive?.intOrNull ?: (baseRev + 1),
                    updatedAt = root["updatedAt"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis(),
                )
            }
            HttpStatusCode.Conflict -> {
                val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
                val rev = root["rev"]?.jsonPrimitive?.intOrNull ?: baseRev
                val raw = (root["state"] as? JsonObject) ?: buildJsonObject {}
                StatePutResult.Conflict(rev, raw, extractMobileSnapshot(raw))
            }
            HttpStatusCode.Unauthorized -> StatePutResult.Unauthorized
            else -> throw IllegalStateException("Sync failed: HTTP ${response.status.value}")
        }
    }

    suspend fun getMedofastStatus(baseUrl: String, cookie: String): MedofastStatusResponse? {
        val response = client.get("$baseUrl/api/medofast/status") {
            header(HttpHeaders.Cookie, cookie)
        }
        if (response.status != HttpStatusCode.OK) return null
        return json.decodeFromString<MedofastStatusResponse>(response.bodyAsText())
    }

    private fun extractMobileSnapshot(rawState: JsonObject): SyncSnapshot {
        val mobileEl = rawState["mobile"] ?: return SyncSnapshot()
        return runCatching { json.decodeFromJsonElement<SyncSnapshot>(mobileEl) }.getOrDefault(SyncSnapshot())
    }
}
