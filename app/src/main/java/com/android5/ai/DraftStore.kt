package com.android5.ai

import android.content.Context

/**
 * Local, app-private composer drafts. SharedPreferences.apply() updates the
 * process-visible value immediately and schedules a disk write off the UI thread.
 * Deliberately excluded from both Android backup rules and portable exports.
 */
internal class DraftStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "chat_drafts", Context.MODE_PRIVATE
    )

    fun read(conversationId: String): String? {
        ConversationIds.requireValid(conversationId)
        return prefs.getString(conversationId, null)
    }

    fun write(conversationId: String, text: String) {
        ConversationIds.requireValid(conversationId)
        val previous = prefs.getString(conversationId, null)
        if (previous == text || (text.isEmpty() && previous == null)) return
        prefs.edit().apply {
            if (text.isEmpty()) remove(conversationId) else putString(conversationId, text)
        }.apply()
    }
}
