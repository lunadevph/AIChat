package com.android5.ai

/** A shareable, Markdown-friendly transcript: visible text only, no hidden reasoning or tool arguments. */
internal object ConversationTranscript {
    fun format(conversation: Conversation, user: String, assistant: String, omittedImage: String): String =
        buildString {
            appendLine(conversation.title)
            conversation.messages.filter { it.role == "user" || it.role == "assistant" }.forEach { message ->
                appendLine()
                appendLine(if (message.role == "user") user else assistant)
                val visible = ReplyImages.remapBackupImages(message.content, emptyMap(), omittedImage)
                if (visible.isNotBlank()) appendLine(visible)
                if (message.localImageUrl != null) appendLine(omittedImage)
            }
        }.trimEnd()
}
