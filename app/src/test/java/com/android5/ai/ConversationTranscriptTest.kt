package com.android5.ai

import org.junit.Assert.*
import org.junit.Test

class ConversationTranscriptTest {
    @Test fun transcriptIncludesVisibleMessagesButNotPrivateMetadata() {
        val conv = Conversation(title = "Fixture conversation", messages = listOf(
            Message(role = "user", content = "Hello", localImageUrl = "/data/private/photo.jpg"),
            Message(role = "assistant", content = "Hi! ![](file:///data/private/image.png) ![](https://example.invalid/picture.png)",
                reasoning = "hidden reasoning", tools = listOf(ToolRun("tool", arguments = "secret arguments"))),
            Message(role = "system", content = "private system instruction")
        ))
        val transcript = ConversationTranscript.format(conv, "You:", "Assistant:", "[image omitted]")
        assertTrue(transcript.startsWith("Fixture conversation"))
        assertTrue(transcript.contains("You:\nHello"))
        assertTrue(transcript.contains("Assistant:\nHi!"))
        assertTrue(transcript.contains("https://example.invalid/picture.png"))
        assertEquals(2, Regex("\\[image omitted\\]").findAll(transcript).count())
        assertFalse(transcript.contains("/data/private"))
        assertFalse(transcript.contains("hidden reasoning"))
        assertFalse(transcript.contains("secret arguments"))
        assertFalse(transcript.contains("private system instruction"))
    }
}
