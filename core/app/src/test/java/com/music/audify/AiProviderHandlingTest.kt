package com.music.audify

import com.music.audify.data.playlist.AiPlaylistRecommender
import com.music.audify.data.playlist.AiProvider
import com.music.audify.data.playlist.AiRequestStatus
import com.music.audify.data.playlist.ProviderReply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProviderHandlingTest {
    @Test fun `provider catalog covers native and OpenAI compatible APIs`() {
        assertTrue(AiProvider.entries.size >= 9)
        assertEquals(AiProvider.ANTHROPIC, AiProvider.fromId("anthropic"))
        assertEquals(AiProvider.GEMINI, AiProvider.fromId("gemini"))
        assertEquals(AiProvider.OPENROUTER, AiProvider.fromId("unknown-provider"))
    }

    @Test fun `provider failures explain auth credits rate and model issues`() {
        assertEquals(AiRequestStatus.INVALID_KEY, AiPlaylistRecommender.mapHttpFailure(401, "{}", AiProvider.OPENAI, "gpt-4o-mini").status)
        assertEquals(AiRequestStatus.INSUFFICIENT_CREDITS, AiPlaylistRecommender.mapHttpFailure(402, "{}", AiProvider.OPENROUTER, "model").status)
        assertEquals(AiRequestStatus.RATE_LIMITED, AiPlaylistRecommender.mapHttpFailure(429, "{}", AiProvider.GROQ, "model").status)
        assertEquals(AiRequestStatus.MODEL_NOT_FOUND, AiPlaylistRecommender.mapHttpFailure(404, "{}", AiProvider.DEEPSEEK, "bad-model").status)
        assertEquals(AiRequestStatus.CONTEXT_TOO_LARGE, AiPlaylistRecommender.mapHttpFailure(400, "{\"error\":{\"message\":\"maximum context length exceeded\"}}", AiProvider.OPENAI, "model").status)
    }

    @Test fun `provider response parser tolerates markdown and rejects incomplete tracks`() {
        val parsed = AiPlaylistRecommender.parseSongRequests(
            """```json
                {"songs":[{"title":"Track One","artist":"Artist One"},{"title":"Missing artist"},{"title":"Track Two","artist":"Artist Two"}]}
                ```""".trimIndent(),
        )
        assertEquals(listOf("Track One" to "Artist One", "Track Two" to "Artist Two"), parsed)
    }

    @Test fun `provider failure mapping includes a user actionable message`() {
        val failure = AiPlaylistRecommender.mapHttpFailure(429, "{}", AiProvider.GROQ, "model")
        assertTrue(failure is ProviderReply.Failure)
        assertTrue(failure.message.contains("rate limit", ignoreCase = true))
        assertTrue(failure.message.contains("Wait", ignoreCase = true))
    }
}
