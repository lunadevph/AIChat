package com.android5.ai

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FileBrowserUiRegressionTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun workspaceListingRefreshAndFolderNavigationComplete() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = ToolFiles.root(context).apply { mkdirs() }
        val folder = File(root, "test-folder-${UUID.randomUUID()}").apply { mkdirs() }
        File(folder, "note.txt").writeText("Temporary test fixture")
        fun awaitList() = compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithTag("file-browser-list", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        try {
            ActivityScenario.launch(ToolFilesActivity::class.java).use {
                awaitList()
                val tag = "file-entry-/workspace/${folder.name}"
                compose.onNodeWithTag("file-browser-list", useUnmergedTree = true)
                    .performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).performClick()
                awaitList()
                val childTag = "$tag/note.txt"
                compose.onNodeWithTag(childTag).assertIsDisplayed()
                compose.onNodeWithContentDescription(context.getString(R.string.file_refresh)).performClick()
                awaitList()
                compose.onNodeWithTag(childTag).assertIsDisplayed()
                assertFalse(compose.onAllNodesWithText(context.getString(R.string.workspace_loading))
                    .fetchSemanticsNodes().isNotEmpty())
                compose.onNodeWithContentDescription(context.getString(R.string.file_parent)).performClick()
                awaitList()
                compose.onNodeWithTag("file-browser-list", useUnmergedTree = true)
                    .performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).assertIsDisplayed()
            }
        } finally { folder.deleteRecursively() }
    }
}
