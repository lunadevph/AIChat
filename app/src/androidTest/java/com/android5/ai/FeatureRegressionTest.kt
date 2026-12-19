package com.android5.ai

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/** Intended for disposable test installations, not an everyday installation with personal chats. */
@RunWith(AndroidJUnit4::class)
class FeatureRegressionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun fileBrowserListsRealAndroidWorkspaceAndPreservesContainment() {
        val root = File(context.cacheDir, "browser-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val browser = ManagedFiles(root, null)
            assertTrue(browser.mkdir("/workspace", "Folder"))
            File(root, "Folder/note.txt").writeText("Android fixture")
            assertEquals(listOf("Folder"), browser.list("/workspace").map { it.name })
            assertEquals("/workspace/Folder/note.txt", browser.list("/workspace/Folder").single().path)
            assertEquals("Android fixture", browser.resolve("/workspace/Folder/note.txt")!!.readText())
            assertNull(browser.resolve("/workspace/../outside"))
            assertNull(browser.resolve("/storage/emulated/0"))
        } finally { root.deleteRecursively() }
    }

    @Test fun interruptedConversationRecoversOnReload() {
        val store = ConversationStore(context)
        val conversation = Conversation(messages = listOf(
            Message(role = "user", content = "hello", timestamp = 1),
            Message(role = "assistant", content = "partial", isStreaming = true, timestamp = 2,
                tools = listOf(ToolRun("mcp_call", state = "running")))
        ))
        try {
            store.saveConversation(conversation)
            val restored = ConversationStore(context).loadConversation(conversation.id)!!
            assertEquals(listOf("hello", "partial"), restored.messages.map { it.content })
            assertFalse(restored.messages.last().isStreaming)
            assertEquals("cancelled", restored.messages.last().tools!!.single().state)
            assertFalse(restored.messages.last().tools!!.single().ok)
        } finally { store.deleteConversation(conversation.id) }
    }

    @Test fun renamingConversationPreservesMessagesAndLastUpdated() {
        val store = ConversationStore(context)
        val chat = Conversation(title = "Original", lastUpdated = 123L,
            messages = listOf(Message(role = "user", content = "Keep this message")))
        try {
            store.saveConversation(chat)
            assertTrue(store.renameConversation(chat.id, "Renamed"))
            assertFalse(store.renameConversation(chat.id, " "))
            assertEquals("Renamed", store.listConversations().single { it.id == chat.id }.title)
            val restored = requireNotNull(store.loadConversation(chat.id))
            assertEquals(123L, restored.lastUpdated)
            assertEquals(chat.messages, restored.messages)
            store.deleteConversation(chat.id)
            assertFalse(store.renameConversation(chat.id, "Missing"))
        } finally { store.deleteConversation(chat.id) }
    }

    @Test fun oldConversationIndexMigratesWithoutLosingMetadata() {
        val dir = File(context.cacheDir, "legacy-index-${UUID.randomUUID()}")
        val chatsDir = File(dir, "chats").apply { mkdirs() }
        val legacy = File(chatsDir, "index.db")
        val id = UUID.randomUUID().toString()
        val isolated = object : android.content.ContextWrapper(context) {
            override fun getFilesDir(): File = dir
        }
        try {
            android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(legacy, null).use { db ->
                db.execSQL("CREATE TABLE conversations (id TEXT PRIMARY KEY, title TEXT, last_updated INTEGER NOT NULL)")
                db.execSQL("INSERT INTO conversations VALUES (?, ?, ?)", arrayOf(id, "Legacy chat", 42L))
            }
            val store = ConversationStore(isolated)
            val migrated = requireNotNull(store.loadConversation(id))
            assertEquals("Legacy chat", migrated.title)
            assertEquals(42L, migrated.lastUpdated)
            assertFalse(migrated.pinned)
            assertTrue(store.setPinned(id, true))
            assertTrue(requireNotNull(store.loadConversation(id)).pinned)
        } finally { dir.deleteRecursively() }
    }

    @Test fun pinningPersistsOrdersAndPreservesMessages() {
        val store = ConversationStore(context)
        val older = Conversation(title = "Favorite", lastUpdated = 1L,
            messages = listOf(Message(role = "user", content = "Keep this")))
        val newer = Conversation(title = "Recent", lastUpdated = 2L)
        try {
            store.saveConversation(older)
            store.saveConversation(newer)
            assertTrue(store.setPinned(older.id, true))
            val reopened = ConversationStore(context)
            val restored = requireNotNull(reopened.loadConversation(older.id))
            assertTrue(restored.pinned)
            assertEquals(older.messages, restored.messages)
            assertEquals(1L, restored.lastUpdated)
            assertEquals(listOf(older.id, newer.id), reopened.listConversations()
                .filter { it.id == older.id || it.id == newer.id }.map { it.id })
            reopened.saveConversation(restored.copy(title = "Updated"))
            assertTrue(requireNotNull(reopened.loadConversation(older.id)).pinned)
            assertTrue(reopened.setPinned(older.id, false))
            assertFalse(requireNotNull(reopened.loadConversation(older.id)).pinned)
        } finally {
            store.deleteConversation(older.id)
            store.deleteConversation(newer.id)
        }
    }

    @Test fun modelFavoritesPersistWithoutCrossProviderCollisions() {
        val settings = SettingsManager(context)
        val original = settings.favoriteModels
        try {
            settings.favoriteModels = ModelFavorites.toggle(emptySet(), "Provider A", "shared/model")
            val reopened = SettingsManager(context).favoriteModels
            assertTrue(ModelFavorites.key("Provider A", "shared/model") in reopened)
            assertFalse(ModelFavorites.key("Provider B", "shared/model") in reopened)
            settings.favoriteModels = ModelFavorites.toggle(reopened, "Provider A", "shared/model")
            assertTrue(SettingsManager(context).favoriteModels.isEmpty())
        } finally { settings.favoriteModels = original }
    }

    @Test fun draftsAreLocalPerConversationAndCanBeCleared() {
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val drafts = DraftStore(context)
        try {
            drafts.write(first, "First unfinished prompt")
            drafts.write(second, "Second unfinished prompt")
            val reopened = DraftStore(context)
            assertEquals("First unfinished prompt", reopened.read(first))
            assertEquals("Second unfinished prompt", reopened.read(second))
            reopened.write(first, "")
            assertNull(DraftStore(context).read(first))
            assertEquals("Second unfinished prompt", DraftStore(context).read(second))
        } finally {
            drafts.write(first, "")
            drafts.write(second, "")
        }
    }

    @Test fun encryptedBackupRestoresAssistantImageAndMcpSettings() {
        val store = ConversationStore(context)
        org.junit.Assume.assumeTrue("Use a fresh emulator for backup tests", store.listConversations().isEmpty())
        val settings = SettingsManager(context)
        val oldEndpoints = settings.mcpEndpoints
        val oldFavorites = settings.favoriteModels
        val png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a6t0AAAAASUVORK5CYII="
        val assistantDir = File(context.filesDir, ReplyImages.DIRECTORY)
        val content = ReplyImages.materialize("![Fixture](data:image/png;base64,$png)", assistantDir)
        val reference = ReplyImages.backupReferences(content, assistantDir).values.single()
        val remote = "![Remote](https://example.invalid/image.png)"
        val chat = Conversation(title = "Assistant image backup", pinned = true, messages = listOf(
            Message(role = "assistant", content = "$content\n\n$remote")
        ))
        val password = "test-only-password".toCharArray()
        val file = File.createTempFile("assistant-backup", ".bin", context.cacheDir)
        val uri = Uri.fromFile(file)
        val endpoint = "https://example.invalid/mcp"
        try {
            settings.mcpEndpoints = listOf(endpoint)
            val favorite = ModelFavorites.key("Fixture", "test-model")
            settings.favoriteModels = setOf(favorite)
            store.saveConversation(chat)
            assertTrue(BackupManager.export(context, uri, password, BackupManager.ExportOptions(true, true, false)))
            assertTrue(reference.delete())
            store.deleteConversation(chat.id)
            settings.mcpEndpoints = emptyList()
            settings.favoriteModels = emptySet()
            assertTrue(BackupManager.import(context, uri, password))
            val restored = requireNotNull(store.loadConversation(chat.id)).messages.single()
            val restoredFile = ReplyImages.backupReferences(restored.content, assistantDir).values.single()
            assertTrue(restored.content.contains(remote))
            assertArrayEquals(android.util.Base64.decode(png, android.util.Base64.DEFAULT), restoredFile.readBytes())
            assertEquals(listOf(endpoint), settings.mcpEndpoints)
            assertEquals(setOf(favorite), settings.favoriteModels)
            assertTrue(requireNotNull(store.loadConversation(chat.id)).pinned)

            // Image-free backups keep the rest of the reply, never the stale file path.
            assertTrue(BackupManager.export(context, uri, password, BackupManager.ExportOptions(true, false, false)))
            store.deleteConversation(chat.id)
            assertTrue(BackupManager.import(context, uri, password))
            val withoutImage = requireNotNull(store.loadConversation(chat.id)).messages.single().content
            assertFalse(withoutImage.contains("file://"))
            assertTrue(withoutImage.contains(remote))
            assertTrue(withoutImage.contains(context.getString(R.string.backup_image_omitted)))
        } finally {
            store.deleteConversation(chat.id)
            settings.mcpEndpoints = oldEndpoints
            settings.favoriteModels = oldFavorites
            reference.delete()
            file.delete()
            password.fill('\u0000')
        }
    }

    @Test fun assistantImageBackupRejectsExternalPathsAndCorruptContent() {
        val dir = File(context.cacheDir, "reply-backup-test-" + UUID.randomUUID()).apply { mkdirs() }
        val outside = File.createTempFile("not-an-assistant-image", ".png", context.cacheDir)
        try {
            outside.writeBytes(byteArrayOf(1, 2, 3))
            assertTrue(ReplyImages.backupReferences("![](${Uri.fromFile(outside)})", dir).isEmpty())
            val forged = "file:///backup/" + "0".repeat(64) + ".png"
            try {
                ReplyImages.restoreBackupImage(forged, byteArrayOf(1, 2, 3), dir)
                fail("Accepted corrupt assistant image")
            } catch (_: IllegalArgumentException) { }
            assertTrue(dir.listFiles()!!.isEmpty())
            val original = "![Old]($forged)"
            assertEquals("omitted", ReplyImages.remapBackupImages(original, emptyMap(), "omitted"))
        } finally {
            outside.delete()
            dir.deleteRecursively()
        }
    }

    @Test fun embeddedAssistantImageIsStoredOnce() {
        val dir = File(context.cacheDir, "test-images-" + UUID.randomUUID())
        val png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a6t0AAAAASUVORK5CYII="
        try {
            val input = "![](data:image/png;base64,$png)"
            val first = ReplyImages.materialize(input, dir)
            assertEquals(first, ReplyImages.materialize(input, dir))
            assertFalse(first.contains("base64"))
            val saved = dir.listFiles()!!.single()
            assertArrayEquals(android.util.Base64.decode(png, android.util.Base64.DEFAULT), saved.readBytes())
            assertTrue(first.contains(Uri.fromFile(saved).toString()))
        } finally { dir.deleteRecursively() }
    }

    @Test fun mcpSettingsRejectInvalidEndpointsAndDeduplicate() {
        val settings = SettingsManager(context)
        val old = settings.mcpEndpoints
        try {
            val local = "http://127.0.0.1:8765/mcp"
            settings.mcpEndpoints = listOf(local, local, "http://example.com/mcp")
            assertEquals(listOf(local), SettingsManager(context).mcpEndpoints)
            assertEquals(local, McpClient.normalizeEndpoint("127.0.0.1:8765"))
            assertEquals(1, McpClient.definitions(listOf(local), setOf("mcp_call")).size)
        } finally { settings.mcpEndpoints = old }
    }

    @Test fun backupRestoresConversationAndAttachment() {
        val store = ConversationStore(context)
        org.junit.Assume.assumeTrue("Use a fresh emulator for conversation backups", store.listConversations().isEmpty())
        val attachment = File(context.filesDir, "img_" + UUID.randomUUID() + ".jpg")
        val bytes = byteArrayOf(1, 2, 3, 4, 5)
        attachment.writeBytes(bytes)
        val conversation = Conversation(messages = listOf(
            Message(role = "user", content = "fixture attachment", localImageUrl = attachment.absolutePath)
        ))
        val backupFile = File.createTempFile("chat-backup", ".bin", context.cacheDir)
        val uri = Uri.fromFile(backupFile)
        val password = "test-only-password".toCharArray()
        var restoredImage: File? = null
        try {
            store.saveConversation(conversation)
            assertTrue(BackupManager.export(context, uri, password, BackupManager.ExportOptions(true, true, false)))
            store.deleteConversation(conversation.id)
            assertTrue(attachment.delete())
            assertTrue(BackupManager.import(context, uri, password))
            val restored = store.loadConversation(conversation.id)!!.messages.single()
            assertEquals("fixture attachment", restored.content)
            restoredImage = File(requireNotNull(restored.localImageUrl))
            assertNotEquals(attachment.absolutePath, restoredImage.absolutePath)
            assertArrayEquals(bytes, restoredImage.readBytes())
        } finally {
            store.deleteConversation(conversation.id)
            restoredImage?.delete()
            attachment.delete()
            backupFile.delete()
            password.fill('\u0000')
        }
    }

    @Test fun settingsAndEncryptedBackupRoundTrip() {
        val settings = SettingsManager(context)
        val old = settings.customInstructions
        val oldStreaming = settings.streamingEnabled
        val oldTheme = settings.themeMode
        val file = File.createTempFile("backup-test", ".bin", context.cacheDir)
        val uri = Uri.fromFile(file)
        val password = "test-only-password".toCharArray()
        try {
            settings.customInstructions = "fixture instructions"
            settings.streamingEnabled = false
            settings.themeMode = "miuix_dark"
            assertFalse(SettingsManager(context).streamingEnabled)
            assertEquals("miuix_dark", SettingsManager(context).themeMode)
            assertTrue(BackupManager.export(context, uri, password, BackupManager.ExportOptions(false, false, false)))
            settings.customInstructions = "changed"
            settings.streamingEnabled = true
            settings.themeMode = "light"
            assertFalse(BackupManager.import(context, uri, "wrong-password".toCharArray()))
            assertEquals("changed", settings.customInstructions)
            assertTrue(settings.streamingEnabled)
            assertTrue(BackupManager.import(context, uri, password))
            assertEquals("fixture instructions", settings.customInstructions)
            assertFalse(settings.streamingEnabled)
            assertEquals("miuix_dark", settings.themeMode)
        } finally {
            settings.customInstructions = old
            settings.streamingEnabled = oldStreaming
            settings.themeMode = oldTheme
            password.fill('\u0000')
            file.delete()
        }
    }
}
