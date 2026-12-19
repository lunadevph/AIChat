package com.android5.ai

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class ManagedFilesTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun foldersAndFilesAreNavigableAndEditable() {
        val workspace = temp.newFolder("workspace")
        val browser = ManagedFiles(workspace, null)
        assertTrue(browser.mkdir("/workspace", "Project"))
        File(workspace, "README.md").writeText("hello")
        File(workspace, "Project/notes.txt").writeText("notes")
        assertEquals(listOf("Project", "README.md"), browser.list("/workspace").map { it.name })
        assertEquals("/workspace/Project/notes.txt", browser.list("/workspace/Project").single().path)
        assertTrue(browser.rename("/workspace/Project/notes.txt", "draft.txt"))
        assertFalse(browser.delete("/workspace/Project"))
        assertTrue(browser.delete("/workspace/Project/draft.txt"))
        assertTrue(browser.delete("/workspace/Project"))
        assertFalse(browser.delete("/workspace"))
    }

    @Test fun sharedStorageNeedsPermissionAndCannotEscape() {
        val workspace = temp.newFolder("workspace")
        val device = temp.newFolder("device")
        File(device, "Download").mkdir()
        val denied = ManagedFiles(workspace, null)
        val allowed = ManagedFiles(workspace, device)
        assertNull(denied.resolve("/storage/emulated/0"))
        assertEquals("Download", allowed.list("/storage/emulated/0").single().name)
        assertNull(allowed.resolve("/storage/emulated/0/../workspace"))
        assertNull(allowed.resolve("/workspace/../device"))
        assertFalse(allowed.mkdir("/workspace", "../device"))
        assertFalse(allowed.delete("/storage/emulated/0"))
        assertFalse(allowed.rename("/storage/emulated/0", "newroot"))
    }

    @Test fun linksAndOverwriteAreRejected() {
        val workspace = temp.newFolder("workspace")
        val outside = temp.newFolder("outside")
        File(outside, "private.txt").writeText("secret")
        Files.createSymbolicLink(File(workspace, "link").toPath(), outside.toPath())
        File(workspace, "a").writeText("a")
        File(workspace, "b").writeText("b")
        val browser = ManagedFiles(workspace, null)
        assertNull(browser.resolve("/workspace/link/private.txt"))
        assertFalse(browser.list("/workspace").any { it.name == "link" })
        assertFalse(browser.rename("/workspace/a", "b"))
        assertEquals("b", File(workspace, "b").readText())
    }
}
