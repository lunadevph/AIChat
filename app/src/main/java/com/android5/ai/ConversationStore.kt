package com.android5.ai

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

class ConversationStore(context: Context) {

    private val context = context.applicationContext
    private val chatsDir = File(context.filesDir, "chats").apply { mkdirs() }
    private val indexDb = File(chatsDir, "index.db")
    private val gson = Gson()

    init {
        migrateLegacyJson()
    }

    fun listConversations(): List<Conversation> {
        val result = mutableListOf<Conversation>()
        val db = SQLiteDatabase.openOrCreateDatabase(indexDb, null)
        try {
            ensureIndexColumns(db)
            val cursor = db.rawQuery(
                "SELECT id, title, last_updated, pinned FROM conversations ORDER BY pinned DESC, last_updated DESC, id",
                null
            )
            cursor.use {
                val idIdx = it.getColumnIndexOrThrow("id")
                val titleIdx = it.getColumnIndexOrThrow("title")
                val updatedIdx = it.getColumnIndexOrThrow("last_updated")
                while (it.moveToNext()) {
                    result.add(
                        Conversation(
                            id = it.getString(idIdx),
                            title = it.getString(titleIdx),
                            lastUpdated = it.getLong(updatedIdx),
                            pinned = it.getInt(it.getColumnIndexOrThrow("pinned")) == 1
                        )
                    )
                }
            }
        } catch (_: SQLiteException) {
        } finally {
            db.close()
        }
        return result
    }

    fun loadConversation(id: String): Conversation? {
        ConversationIds.requireValid(id)
        val index = SQLiteDatabase.openOrCreateDatabase(indexDb, null)
        var meta: Conversation? = null
        try {
            ensureIndexColumns(index)
            val cursor = index.rawQuery(
                "SELECT id, title, last_updated, pinned FROM conversations WHERE id = ?",
                arrayOf(id)
            )
            cursor.use {
                if (it.moveToFirst()) {
                    meta = Conversation(
                        id = it.getString(it.getColumnIndexOrThrow("id")),
                        title = it.getString(it.getColumnIndexOrThrow("title")),
                        lastUpdated = it.getLong(it.getColumnIndexOrThrow("last_updated")),
                        pinned = it.getInt(it.getColumnIndexOrThrow("pinned")) == 1
                    )
                }
            }
        } finally {
            index.close()
        }
        if (meta == null) return null

        val dbFile = chatDbFile(id)
        if (!dbFile.exists()) return meta

        val messages = mutableListOf<Message>()
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS messages (" +
                    "id TEXT PRIMARY KEY, role TEXT NOT NULL, content TEXT NOT NULL, " +
                    "reasoning TEXT, local_image_url TEXT, is_streaming INTEGER NOT NULL DEFAULT 0, " +
                    "is_error INTEGER NOT NULL DEFAULT 0, tools TEXT, timestamp INTEGER NOT NULL)"
            )
            ensureMessageColumns(db)
            val cursor = db.rawQuery(
                "SELECT id, role, content, reasoning, local_image_url, is_streaming, is_error, tools, timestamp " +
                    "FROM messages ORDER BY timestamp ASC, rowid ASC",
                null
            )
            cursor.use {
                val idIdx = it.getColumnIndexOrThrow("id")
                val roleIdx = it.getColumnIndexOrThrow("role")
                val contentIdx = it.getColumnIndexOrThrow("content")
                val reasoningIdx = it.getColumnIndexOrThrow("reasoning")
                val imageIdx = it.getColumnIndexOrThrow("local_image_url")
                val streamingIdx = it.getColumnIndexOrThrow("is_streaming")
                val errorIdx = it.getColumnIndexOrThrow("is_error")
                val toolsIdx = it.getColumnIndexOrThrow("tools")
                val tsIdx = it.getColumnIndexOrThrow("timestamp")
                while (it.moveToNext()) {
                    val toolsJson = it.getString(toolsIdx)?.takeIf { v -> !v.isBlank() && v != "null" }
                    val tools = if (toolsJson != null) {
                        try {
                            val type = object : com.google.gson.reflect.TypeToken<List<ToolRun>>() {}.type
                            gson.fromJson<List<ToolRun>>(toolsJson, type)
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                    messages.add(
                        Message(
                            id = it.getString(idIdx),
                            role = it.getString(roleIdx),
                            content = it.getString(contentIdx),
                            reasoning = it.getString(reasoningIdx)?.takeIf { r -> !r.isBlank() && r != "null" },
                            localImageUrl = it.getString(imageIdx)?.takeIf { v -> !v.isBlank() && v != "null" },
                            // A saved conversation never has a reply still arriving.
                            isStreaming = false,
                            isError = it.getInt(errorIdx) == 1,
                            tools = tools?.map { tool ->
                                if (tool.state == "queued" || tool.state == "running") tool.copy(state = "cancelled", ok = false) else tool
                            },
                            timestamp = it.getLong(tsIdx)
                        )
                    )
                }
            }
        } catch (_: SQLiteException) {
            return meta
        } finally {
            db.close()
        }
        return meta?.copy(messages = messages)
    }

    fun saveConversation(conversation: Conversation) {
        ConversationIds.requireValid(conversation.id)
        // Messages in per-chat db
        val db = SQLiteDatabase.openOrCreateDatabase(chatDbFile(conversation.id), null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS messages (" +
                    "id TEXT PRIMARY KEY, role TEXT NOT NULL, content TEXT NOT NULL, " +
                    "reasoning TEXT, local_image_url TEXT, is_streaming INTEGER NOT NULL DEFAULT 0, " +
                    "is_error INTEGER NOT NULL DEFAULT 0, tools TEXT, timestamp INTEGER NOT NULL)"
            )
            ensureMessageColumns(db)
            db.beginTransaction()
            try {
                db.execSQL("DELETE FROM messages")
                conversation.messages.forEach { msg ->
                    db.execSQL(
                        "INSERT INTO messages (id, role, content, reasoning, local_image_url, is_streaming, is_error, tools, timestamp) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(
                            msg.id,
                            msg.role,
                            msg.content,
                            msg.reasoning,
                            msg.localImageUrl,
                            if (msg.isStreaming) 1 else 0,
                            if (msg.isError) 1 else 0,
                            if (msg.tools != null) gson.toJson(msg.tools) else null,
                            msg.timestamp
                        )
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } finally {
            db.close()
        }
        // Index row
        val index = SQLiteDatabase.openOrCreateDatabase(indexDb, null)
        try {
            ensureIndexColumns(index)
            index.execSQL(
                "INSERT OR REPLACE INTO conversations (id, title, last_updated, pinned) VALUES (?, ?, ?, ?)",
                arrayOf<Any?>(conversation.id, conversation.title, conversation.lastUpdated, if (conversation.pinned) 1 else 0)
            )
        } finally {
            index.close()
        }
    }

    /** Update metadata only; renaming must never overwrite message rows or a live reply. */
    fun renameConversation(id: String, title: String): Boolean {
        ConversationIds.requireValid(id)
        if (!indexDb.exists() || title.isBlank()) return false
        return try {
            val index = SQLiteDatabase.openDatabase(indexDb.path, null, SQLiteDatabase.OPEN_READWRITE)
            try {
                val values = android.content.ContentValues().apply { put("title", title) }
                index.update("conversations", values, "id = ?", arrayOf(id)) == 1
            } finally {
                index.close()
            }
        } catch (_: SQLiteException) {
            false
        }
    }

    /** Pinning changes only index metadata; it does not rewrite the messages. */
    fun setPinned(id: String, pinned: Boolean): Boolean {
        ConversationIds.requireValid(id)
        if (!indexDb.exists()) return false
        return try {
            val index = SQLiteDatabase.openDatabase(indexDb.path, null, SQLiteDatabase.OPEN_READWRITE)
            try {
                ensureIndexColumns(index)
                val values = android.content.ContentValues().apply { put("pinned", if (pinned) 1 else 0) }
                index.update("conversations", values, "id = ?", arrayOf(id)) == 1
            } finally {
                index.close()
            }
        } catch (_: SQLiteException) {
            false
        }
    }

    private fun ensureIndexColumns(db: SQLiteDatabase) {
        db.beginTransaction()
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS conversations (" +
                "id TEXT PRIMARY KEY, title TEXT, last_updated INTEGER NOT NULL, pinned INTEGER NOT NULL DEFAULT 0)")
            val hasPinned = db.rawQuery("PRAGMA table_info(conversations)", null).use { cursor ->
                val name = cursor.getColumnIndexOrThrow("name")
                var found = false
                while (cursor.moveToNext()) if (cursor.getString(name) == "pinned") found = true
                found
            }
            if (!hasPinned) db.execSQL("ALTER TABLE conversations ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteConversation(id: String) {
        ConversationIds.requireValid(id)
        val index = SQLiteDatabase.openOrCreateDatabase(indexDb, null)
        try {
            index.execSQL("DELETE FROM conversations WHERE id = ?", arrayOf(id))
        } finally {
            index.close()
        }
        SQLiteDatabase.deleteDatabase(chatDbFile(id))
    }

    /** CREATE TABLE IF NOT EXISTS does not upgrade databases from older app builds. */
    private fun ensureMessageColumns(db: SQLiteDatabase) {
        val columns = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(messages)", null).use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) columns += cursor.getString(name)
        }
        val optional = mapOf("reasoning" to "TEXT", "local_image_url" to "TEXT",
            "is_streaming" to "INTEGER NOT NULL DEFAULT 0", "is_error" to "INTEGER NOT NULL DEFAULT 0",
            "tools" to "TEXT", "timestamp" to "INTEGER NOT NULL DEFAULT 0")
        optional.filterKeys { it !in columns }.forEach { (name, type) ->
            db.execSQL("ALTER TABLE messages ADD COLUMN $name $type")
        }
    }

    private fun chatDbFile(id: String): File {
        ConversationIds.requireValid(id)
        return File(chatsDir, "$id.db")
    }

    private fun migrateLegacyJson() {
        val prefs = context.getSharedPreferences("ai_chat_prefs", Context.MODE_PRIVATE)
        val json = prefs.getString("conversations_list", null) ?: return
        val type = object : TypeToken<List<Conversation>>() {}.type
        val old = try {
            gson.fromJson<List<Conversation>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            return
        }
        val existing = listConversations().map { it.id }.toSet()
        old.filterNot { it.id in existing }.forEach { conv ->
            saveConversation(conv.copy(messages = conv.messages.map { it.copy(isStreaming = false) }))
        }
        prefs.edit().remove("conversations_list").apply()
    }
}
