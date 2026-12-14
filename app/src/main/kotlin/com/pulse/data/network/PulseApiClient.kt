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
        val cleanUrl = normalizeUrl(baseUrl)
        val response: HttpResponse = client.post("$cleanUrl/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("password", kotlinx.serialization.json.JsonPrimitive(password)) })
        }
        if (response.status != HttpStatusCode.OK) return null
        val setCookie = response.headers[HttpHeaders.SetCookie] ?: return null
        return setCookie.substringBefore(";")
    }

    suspend fun getPlan(baseUrl: String, cookie: String): PlanManifest? {
        val cleanUrl = normalizeUrl(baseUrl)
        val response = client.get("$cleanUrl/api/plan") {
            header(HttpHeaders.Cookie, cookie)
        }
        if (response.status != HttpStatusCode.OK) return null
        if (response.contentType()?.match(ContentType.Application.Json) != true) return null
        val text = response.bodyAsText().trimStart()
        if (!text.startsWith("{")) return null
        return runCatching {
            val root = json.parseToJsonElement(text).jsonObject
            val planEl = root["plan"] ?: return null
            if (planEl.toString() == "null") return null
            json.decodeFromJsonElement<PlanManifest>(planEl)
        }.getOrNull()
    }

    suspend fun getState(baseUrl: String, cookie: String): StateGetResult? {
        val cleanUrl = normalizeUrl(baseUrl)
        val response = client.get("$cleanUrl/api/state") {
            header(HttpHeaders.Cookie, cookie)
        }
        if (response.status != HttpStatusCode.OK) return null
        val text = response.bodyAsText().trimStart()
        if (!text.startsWith("{")) return null
        val root = json.parseToJsonElement(text).jsonObject
        val rev = root["rev"]?.jsonPrimitive?.intOrNull ?: 0
        val updatedAt = root["updatedAt"]?.jsonPrimitive?.longOrNull ?: 0L
        val rawState = (root["state"] as? JsonObject) ?: buildJsonObject {}
        val snapshot = extractMobileSnapshot(rawState)
        return StateGetResult(rev, updatedAt, rawState, snapshot)
    }

    private fun normalizeUrl(baseUrl: String): String =
        baseUrl.trim().trimEnd('/').let { url ->
            if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        }

    suspend fun putState(
        baseUrl: String,
        cookie: String,
        baseRev: Int,
        existingRawState: JsonObject,
        snapshot: SyncSnapshot,
    ): StatePutResult {
        // Sync both web `done`/`doneAt` map AND `mobile` namespace so Web and Android stay unified
        val mergedState = buildJsonObject {
            for ((k, v) in existingRawState) {
                if (k != "mobile" && k != "done" && k != "doneAt") put(k, v)
            }
            val existingDone = (existingRawState["done"] as? JsonObject) ?: buildJsonObject {}
            val existingDoneAt = (existingRawState["doneAt"] as? JsonObject) ?: buildJsonObject {}
            put(
                "done",
                buildJsonObject {
                    for ((k, v) in existingDone) put(k, v)
                    for ((tid, tp) in snapshot.taskProgress) {
                        if (tp.completed) put(tid.toString(), kotlinx.serialization.json.JsonPrimitive(1))
                    }
                }
            )
            put(
                "doneAt",
                buildJsonObject {
                    for ((k, v) in existingDoneAt) put(k, v)
                    for ((tid, tp) in snapshot.taskProgress) {
                        put(tid.toString(), kotlinx.serialization.json.JsonPrimitive(tp.updatedAt))
                    }
                }
            )
            put("mobile", json.encodeToJsonElement(snapshot))
        }
        val body = buildJsonObject {
            put("baseRev", kotlinx.serialization.json.JsonPrimitive(baseRev))
            put("state", mergedState)
        }
        val cleanUrl = normalizeUrl(baseUrl)
        val response = client.put("$cleanUrl/api/state") {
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
        val cleanUrl = normalizeUrl(baseUrl)
        val response = client.get("$cleanUrl/api/medofast/status") {
            header(HttpHeaders.Cookie, cookie)
        }
        if (response.status != HttpStatusCode.OK) return null
        if (response.contentType()?.match(ContentType.Application.Json) != true) return null
        return runCatching { json.decodeFromString<MedofastStatusResponse>(response.bodyAsText()) }.getOrNull()
    }

    private fun extractMobileSnapshot(rawState: JsonObject): SyncSnapshot {
        val base = rawState["mobile"]?.let {
            runCatching { json.decodeFromJsonElement<SyncSnapshot>(it) }.getOrNull()
        } ?: SyncSnapshot()
        val webDone = rawState["done"] as? JsonObject ?: return base
        val webDoneAt = rawState["doneAt"] as? JsonObject
        val mergedProgress = base.taskProgress.toMutableMap()
        for ((k, v) in webDone) {
            val id = k.toIntOrNull() ?: continue
            val isDone = v.jsonPrimitive.content.let { it == "1" || it == "true" }
            val ts = webDoneAt?.get(k)?.jsonPrimitive?.longOrNull ?: 1L
            val cur = mergedProgress[id]
            if (cur == null || ts > cur.updatedAt) {
                mergedProgress[id] = com.pulse.domain.model.TaskProgress(
                    taskId = id,
                    completed = isDone,
                    completedAt = if (isDone) ts else null,
                    actualMinutes = cur?.actualMinutes ?: 0,
                    updatedAt = ts,
                )
            }
        }
        return base.copy(taskProgress = mergedProgress)
    }
}
