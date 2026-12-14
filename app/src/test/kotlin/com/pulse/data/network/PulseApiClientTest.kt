package com.pulse.data.network

import com.pulse.domain.engine.SyncSnapshot
import com.pulse.domain.model.TaskProgress
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PulseApiClientTest {
    @Test
    fun `putState preserves unknown top-level web keys inside state payload`() = runTest {
        var capturedBody = ""
        val engine = MockEngine { req ->
            capturedBody = (req.body as io.ktor.http.content.OutgoingContent.ByteArrayContent).bytes().decodeToString()
            respond(
                content = """{"rev": 4, "updatedAt": 9999}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val client = PulseApiClient(engine)
        val existingWebState = buildJsonObject {
            put("done", buildJsonObject { put("22", kotlinx.serialization.json.JsonPrimitive(true)) })
            put("webTheme", kotlinx.serialization.json.JsonPrimitive("dark"))
        }
        val snapshot = SyncSnapshot(
            taskProgress = mapOf(22 to TaskProgress(22, true, 1000L, 47, 1000L)),
        )

        val result = client.putState("https://example.com", "pulse_session=abc", 3, existingWebState, snapshot)
        assertTrue(result is StatePutResult.Success)
        assertEquals(4, (result as StatePutResult.Success).rev)

        val sentJson = Json.parseToJsonElement(capturedBody).jsonObject
        val stateObj = sentJson["state"]!!.jsonObject
        assertEquals("dark", stateObj["webTheme"]!!.jsonPrimitive.content)
        assertTrue("done" in stateObj)
        assertTrue("mobile" in stateObj)
    }

    @Test
    fun `getPlan returns null instead of throwing when server responds with HTML SPA fallback`() = runTest {
        val engine = MockEngine {
            respond(
                content = "<!doctype html><html><body>Pulse</body></html>",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.Html.toString()),
            )
        }
        val client = PulseApiClient(engine)
        assertNull(client.getPlan("https://pulse-study-private.pages.dev", "pulse_session=abc"))
    }
}
