package com.pulse.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeroKeyPromptBridgeTest {

    @Test
    fun `parseProposalJson strips markdown fences and noisy wrapper text`() {
        val noisy = """
            حتما! این هم برنامه پیشنهادی شما:
            ```json
            {
              "summaryFa": "۳ تسک ساخته شد",
              "tasksToCreate": [
                { "title": "فصل ۱ فیزیک", "subjectName": "فیزیک", "estimatedMinutes": 40 }
              ]
            }
            ```
            موفق باشید!
        """.trimIndent()

        val result = ZeroKeyPromptBridge.parseProposalJson(noisy)
        assertTrue(result.isSuccess)
        val prop = result.getOrThrow()
        assertEquals("۳ تسک ساخته شد", prop.summaryFa)
        assertEquals(1, prop.tasksToCreate.size)
        assertEquals(40, prop.tasksToCreate.first().estimatedMinutes)
    }

    @Test
    fun `parseProposalJson rejects malformed or empty json`() {
        assertTrue(ZeroKeyPromptBridge.parseProposalJson("بدون json").isFailure)
        assertTrue(
            ZeroKeyPromptBridge.parseProposalJson("""{"summaryFa":"خالی","tasksToCreate":[]}""").isFailure,
        )
    }
}
