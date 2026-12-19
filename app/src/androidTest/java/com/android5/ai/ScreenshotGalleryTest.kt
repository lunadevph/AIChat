package com.android5.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android5.ai.ui.theme.AIChatTheme
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * An opt-in gallery of real app screens, captured on a disposable emulator.
 * Never run this against a personal installation. No real provider keys or chats are used.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotGalleryTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private fun label(id: Int) = context.getString(id)
    private fun text(id: Int) = compose.onNodeWithText(label(id))
    private fun action(id: Int) = compose.onNodeWithContentDescription(label(id))

    private fun capture(name: String) {
        compose.waitForIdle()
        // Compose idleness doesn't cover the Android window transition or Coil
        // image decode. Give the window a frame to settle before taking its image.
        Thread.sleep(500)
        compose.waitForIdle()
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot()) {
            "Screenshot unavailable: $name"
        }
        try {
            val directory = File(context.filesDir, "ci-screenshots").apply { mkdirs() }
            val image = File(directory, "$name.png")
            image.outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }

        } finally { bitmap.recycle() }
    }

    private fun hideKeyboard(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity { activity ->
            val input = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            input.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
        compose.waitForIdle()
    }

    // Use an actual software keyboard, not synthetic padding. Check that its
    // dismissal returns the composer to the exact pre-keyboard bottom position.
    private fun verifyKeyboardDismissal(scenario: ActivityScenario<MainActivity>) {
        fun imeVisible(): Boolean {
            var visible = false
            scenario.onActivity { activity ->
                visible = ViewCompat.getRootWindowInsets(activity.window.decorView)
                    ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            }
            return visible
        }
        fun composerBottom() = compose.onNodeWithTag("chat-composer-surface", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.bottom
        val initial = composerBottom()
        compose.onNodeWithTag("chat-composer").performClick()
        scenario.onActivity { activity ->
            ViewCompat.getWindowInsetsController(activity.window.decorView)
                ?.show(WindowInsetsCompat.Type.ime())
        }
        compose.waitUntil(timeoutMillis = 10_000) { imeVisible() && composerBottom() < initial - 24f }
        capture("03a-chat-keyboard")
        hideKeyboard(scenario)
        compose.waitUntil(timeoutMillis = 10_000) {
            !imeVisible() && kotlin.math.abs(composerBottom() - initial) <= 4f
        }
        capture("03b-chat-keyboard-dismissed")
    }

    @Test fun captureGallery() {
        assumeTrue("Run with the screenshot task on a disposable emulator",
            InstrumentationRegistry.getArguments().getString("captureScreenshots") == "true")
        val settings = SettingsManager(context)
        val store = ConversationStore(context)
        check(!settings.isSetupComplete && store.listConversations().isEmpty()) {
            "Screenshot gallery requires a fresh installation with no accounts or chats"
        }
        File(context.filesDir, "ci-screenshots").deleteRecursively()

        instrumentation.runOnMainSync { settings.themeMode = "light" }
        ActivityScenario.launch(SetupActivity::class.java).use {
            text(R.string.setup_subtitle).assertIsDisplayed()
            capture("01-setup")
        }

        // A deliberately unreachable loopback address: fallback models are local,
        // and the fixture never sends a completion to a network provider.
        val provider = "Preview provider"
        instrumentation.runOnMainSync {
            settings.customProviders = listOf(Providers.Custom(
                name = provider, baseUrl = "https://127.0.0.1:9/v1/",
                models = listOf("preview-assistant", "preview-fast", "preview-vision"),
                defaultModel = "preview-assistant"
            ))
            settings.selectedProvider = provider
            check(settings.setApiKey(provider, "screenshot-fixture-not-a-real-key"))
            settings.selectedModel = "preview-assistant"
            settings.webSearchEnabled = false
        }
        // Avoid a live update check during the main activity's launch.
        context.getSharedPreferences("update_checker", Context.MODE_PRIVATE).edit()
            .putLong(UpdateChannels.cacheKey("last_check_ms", settings.updateChannel), System.currentTimeMillis())
            .commit()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            text(R.string.empty_greeting).assertIsDisplayed()
            capture("02-home-light")
            // Starter selection is editable; it must not create a message.
            text(R.string.suggestion_debug_title).performClick()
            compose.onNodeWithTag("chat-composer").assertTextContains(label(R.string.suggestion_debug_prompt))
            hideKeyboard(scenario)
            assertTrue(store.loadConversation(requireNotNull(settings.currentConversationId))!!.messages.isEmpty())
        }

        val root = File(context.filesDir, ToolFiles.DIR).apply { mkdirs() }
        val image = File(root, "preview-illustration.png")
        createFixtureImage(image)
        File(root, "project-notes.txt").writeText("Screenshot fixture only. No personal files.")
        File(root, "Project").mkdirs()
        File(root, "Project/outline.md").writeText("Example project outline")
        val first = Conversation(title = "Android performance",
            messages = listOf(
                Message(role = "user", content = "How can I make my Android app faster?"),
                Message(role = "assistant", content = "**Start with the basics.**\n\n• Keep work off the main thread.\n• Decode images at display size.\n• Measure before optimizing.\n\n![Preview illustration](preview-illustration.png)")
            ))
        val second = Conversation(title = "Weekend project",
            messages = listOf(Message(role = "user", content = "Plan a small coding project."),
                Message(role = "assistant", content = "Build a journal app with a simple offline database.")))
        val failed = Conversation(title = "Connection recovery", messages = listOf(
            Message(role = "user", content = "Summarize these notes."),
            Message(role = "assistant", content = "Could not connect to the preview provider. Try again when you are online.", isError = true)
        ))
        listOf(first, second, failed).forEach(store::saveConversation)
        settings.currentConversationId = first.id
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithTag("chat-composer").assertIsDisplayed()
            capture("03-chat-light")
            verifyKeyboardDismissal(scenario)
            action(R.string.desc_open_menu).performClick()
            text(R.string.label_conversations).assertIsDisplayed()
            hideKeyboard(scenario)
            capture("04-history")
            compose.onNodeWithContentDescription(context.getString(R.string.chat_actions_for, second.title)).performClick()
            text(R.string.chat_pin).performClick()
            assertTrue(requireNotNull(store.loadConversation(second.id)).pinned)
            capture("04b-pinned-history")
            compose.onNodeWithTag("conversation-search").performTextInput("Weekend")
            text(R.string.chat_no_matches).assertDoesNotExist()
            compose.onNodeWithText(second.title).assertIsDisplayed()
            compose.onNodeWithText(first.title).assertDoesNotExist()
            hideKeyboard(scenario)
            capture("05-history-search")
            compose.onNodeWithContentDescription(context.getString(R.string.chat_actions_for, second.title)).performClick()
            text(R.string.chat_rename).performClick()
            compose.onNodeWithTag("conversation-rename").performTextReplacement("Weekend ideas")
            text(R.string.chat_save).performClick()
            compose.onNodeWithText("Weekend ideas").assertIsDisplayed()
            assertEquals("Weekend ideas", store.loadConversation(second.id)?.title)
            compose.onNodeWithContentDescription(context.getString(R.string.chat_actions_for, "Weekend ideas")).performClick()
            text(R.string.chat_delete).performClick()
            text(R.string.chat_delete_title).assertIsDisplayed()
            capture("06-delete-confirmation")
            text(R.string.btn_cancel).performClick()
            assertNotNull(store.loadConversation(second.id))
            action(R.string.chat_clear_search).performClick()
            compose.onNodeWithText("Weekend ideas").performClick()
            compose.onNodeWithTag("chat-composer").performTextReplacement("Unsent draft")
            hideKeyboard(scenario)
            action(R.string.desc_open_menu).performClick()
            compose.onNodeWithText(first.title).performClick()
            action(R.string.desc_open_menu).performClick()
            compose.onNodeWithText("Weekend ideas").performClick()
            compose.onNodeWithTag("chat-composer").assertTextContains("Unsent draft")
            hideKeyboard(scenario)
            action(R.string.menu_change_model).performClick()
            text(R.string.menu_change_model).assertIsDisplayed()
            capture("07-model-picker")
            compose.onAllNodesWithContentDescription(label(R.string.model_add_favorite))
                .onFirst().assertIsDisplayed().performClick()
            assertEquals(1, settings.favoriteModels.size)
            text(R.string.model_favorites).performClick()
            compose.onAllNodesWithContentDescription(label(R.string.model_remove_favorite))
                .assertCountEquals(1)
            capture("07b-favorite-models")
        }

        // Reopen the activity with a fresh ViewModel, not only a chat switch.
        settings.currentConversationId = second.id
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithTag("chat-composer").assertTextContains("Unsent draft")
            compose.onNodeWithTag("chat-composer").performTextClearance()
            hideKeyboard(scenario)
        }
        settings.currentConversationId = first.id
        instrumentation.runOnMainSync { settings.themeMode = "dark" }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("chat-composer").assertIsDisplayed()
            capture("08-chat-dark")
        }
        settings.currentConversationId = failed.id
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("chat-composer").assertIsDisplayed()
            capture("09-reply-recovery")
        }

        instrumentation.runOnMainSync { settings.themeMode = "light" }
        ActivityScenario.launch(SettingsActivity::class.java).use {
            text(R.string.settings_title).assertIsDisplayed()
            capture("10-settings")
            text(R.string.settings_appearance_title).performScrollTo().performClick()
            text(R.string.appearance_intro).assertIsDisplayed()
            capture("11-appearance")
        }
        ActivityScenario.launch(SettingsActivity::class.java).use {
            text(R.string.settings_backup_title).performScrollTo().performClick()
            text(R.string.backup_settings_intro).assertIsDisplayed()
            capture("12-backup")
        }
        assertTrue(ManagedFiles(root, null).list("/workspace").any { it.name == "project-notes.txt" })
        ActivityScenario.launch(ToolFilesActivity::class.java).use {
            try {
                awaitFileBrowser()
                compose.onNodeWithTag("file-browser-list", useUnmergedTree = true)
                    .performScrollToNode(hasTestTag("file-entry-/workspace/project-notes.txt"))
                compose.onNodeWithTag("file-entry-/workspace/project-notes.txt").assertIsDisplayed()
                capture("13-tool-files")
                compose.onNodeWithTag("file-entry-/workspace/project-notes.txt").performClick()
                compose.waitUntil(timeoutMillis = 10_000) {
                    compose.onAllNodesWithText("Screenshot fixture only. No personal files.",
                        useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
                }
                capture("13a-file-preview")
                text(R.string.btn_close).performClick()
            } catch (e: Throwable) {
                capture("13-file-browser-diagnostic")
                throw e
            }
        }
        ActivityScenario.launch(DebugActivity::class.java).use {
            text(R.string.diagnostics_title).assertIsDisplayed()
            capture("14-diagnostics")
        }
        ActivityScenario.launch(UpdateActivity::class.java).use {
            text(R.string.settings_update_title).assertIsDisplayed()
            capture("15-updates")
        }

        // CrashActivity runs in a separate process. Render its real composable
        // with a synthetic error instead of intentionally crashing the app.
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.enableEdgeToEdge()
                activity.setContent {
                    AIChatTheme("light") {
                        CrashScreen("Synthetic error for UI preview",
                            "java.lang.IllegalStateException: Preview only\n    at com.android5.ai.ScreenshotGalleryTest",
                            onCopy = {}, onRestart = {})
                    }
                }
            }
            text(R.string.crash_restart).assertIsDisplayed()
            capture("16-crash-recovery")
        }

        // Exercise the actual theme switcher, not a separate demonstration UI.
        ActivityScenario.launch(SettingsActivity::class.java).use {
            text(R.string.settings_appearance_title).performScrollTo().performClick()
            compose.onNodeWithTag("theme-family-miuix").performClick()
            assertEquals("miuix", settings.themeMode)
            compose.onNodeWithTag("appearance-options").performScrollToNode(hasTestTag("theme-mode-miuix_light"))
            compose.onNodeWithTag("theme-mode-miuix_light").performClick()
            assertEquals("miuix_light", settings.themeMode)
            capture("17-miuix-appearance")
        }
        ActivityScenario.launch(SettingsActivity::class.java).use {
            text(R.string.settings_title).assertIsDisplayed()
            capture("18-miuix-settings")
        }
        settings.currentConversationId = first.id
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("chat-composer").assertIsDisplayed()
            capture("19-miuix-chat-light")
            action(R.string.menu_change_model).performClick()
            text(R.string.menu_change_model).assertIsDisplayed()
            capture("20-miuix-model-picker")
        }
        ActivityScenario.launch(ToolFilesActivity::class.java).use {
            awaitFileBrowser()
            capture("22-miuix-file-browser")
        }
        instrumentation.runOnMainSync { settings.themeMode = "miuix_dark" }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("chat-composer").assertIsDisplayed()
            capture("21-miuix-chat-dark")
        }
        instrumentation.runOnMainSync { settings.themeMode = "light" }
    }

    private fun awaitFileBrowser() {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithTag("file-browser-list", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun createFixtureImage(file: File) {
        val bitmap = Bitmap.createBitmap(600, 240, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(226, 235, 251))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = Color.rgb(53, 82, 148)
            canvas.drawRoundRect(32f, 32f, 568f, 208f, 28f, 28f, paint)
            paint.color = Color.rgb(193, 218, 250)
            for (i in 0..3) {
                val left = 72f + 120f * i
                canvas.drawRoundRect(left, 166f - 24f * i, left + 90f, 184f, 8f, 8f, paint)
            }
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { bitmap.recycle() }
    }
}
