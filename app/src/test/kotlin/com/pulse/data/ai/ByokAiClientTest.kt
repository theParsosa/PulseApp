package com.pulse.data.ai

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ByokAiClientTest {

    @Test
    fun `gemini adapter parses valid proposal json`() = runBlocking {
        val geminiPayload = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"summaryFa\":\"برنامه ریاضی ساخته شد\",\"tasksToCreate\":[{\"title\":\"مرور انتگرال\",\"subjectName\":\"ریاضی\",\"estimatedMinutes\":45}],\"flashcardsToCreate\":[],\"reschedules\":[]}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val client = ByokAiClient(
            MockEngine { request ->
                assertTrue(request.url.toString().contains("generativelanguage.googleapis.com"))
                respond(
                    content = geminiPayload,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            },
        )

        val res = client.generateProposal(
            config = AiProviderConfig(AiProviderType.GEMINI, "gemini-2.5-flash"),
            apiKey = "test-key",
            prompt = "test",
        )
        assertTrue(res.isSuccess)
        val proposal = res.getOrThrow()
        assertEquals("برنامه ریاضی ساخته شد", proposal.summaryFa)
        assertEquals(1, proposal.tasksToCreate.size)
        assertEquals("مرور انتگرال", proposal.tasksToCreate.first().title)
    }

    @Test
    fun `openai adapter maps 401 and 429 errors cleanly`() = runBlocking {
        val client401 = ByokAiClient(
            MockEngine {
                respond(
                    content = """{"error":{"message":"invalid key"}}""",
                    status = HttpStatusCode.Unauthorized,
                )
            },
        )
        val res401 = client401.generateProposal(
            config = AiProviderConfig(AiProviderType.OPENAI, "gpt-4o-mini"),
            apiKey = "bad-key",
            prompt = "test",
        )
        assertTrue(res401.isFailure)
        assertTrue(res401.exceptionOrNull()?.message?.contains("401") == true)

        val client429 = ByokAiClient(
            MockEngine {
                respond(content = "rate limit", status = HttpStatusCode.TooManyRequests)
            },
        )
        val res429 = client429.generateProposal(
            config = AiProviderConfig(AiProviderType.OPENROUTER, "google/gemini-2.5-flash"),
            apiKey = "ok-key",
            prompt = "test",
        )
        assertTrue(res429.isFailure)
        assertTrue(res429.exceptionOrNull()?.message?.contains("429") == true)
    }
}
