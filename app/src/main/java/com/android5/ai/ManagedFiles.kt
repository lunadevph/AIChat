package com.android5.ai

import java.io.File
import java.nio.file.Files

/** The file browser's two roots. Every operation revalidates containment. */
internal class ManagedFiles(private val workspace: File, private val shared: File?) {
    companion object {
        const val WORKSPACE = "/workspace"
        const val SHARED = "/storage/emulated/0"
        fun isWorkspace(path: String) = path == WORKSPACE || path.startsWith("$WORKSPACE/")
        fun parent(path: String): String? =
            if (path == WORKSPACE || path == SHARED) null else path.substringBeforeLast('/')
        fun validName(name: String) = name.isNotBlank() && name != "." && name != ".." &&
            name.none { it == '/' || it == '\\' || it.code < 32 }
    }

    data class Entry(val path: String, val name: String, val directory: Boolean, val size: Long, val modified: Long)

    fun resolve(path: String): File? {
        val (root, prefix) = when {
            isWorkspace(path) -> workspace to WORKSPACE
            path == SHARED || path.startsWith("$SHARED/") -> (shared ?: return null) to SHARED
            else -> return null
        }
        return try {
            val canonicalRoot = root.canonicalFile
            var current = canonicalRoot
            val suffix = path.removePrefix(prefix).removePrefix("/")
            if (suffix.isEmpty()) return current
            for (part in suffix.split('/')) {
                if (!validName(part)) return null
                val child = File(current, part)
                // Do not follow links, including links to a different directory inside the root.
                if (Files.isSymbolicLink(child.toPath())) return null
                val canonical = child.canonicalFile
                if (!canonical.path.startsWith(canonicalRoot.path + File.separator)) return null
                current = canonical
            }
            current
        } catch (_: Exception) { null }
    }

    fun list(path: String): List<Entry> {
        val dir = resolve(path) ?: error("Folder unavailable")
        if (path == WORKSPACE && !dir.exists()) check(dir.mkdirs())
        return (dir.listFiles() ?: error("Folder unavailable"))
            .mapNotNull { file ->
                val child = "$path/${file.name}"
                val safe = resolve(child) ?: return@mapNotNull null
                Entry(child, safe.name, safe.isDirectory, if (safe.isDirectory) 0 else safe.length(), safe.lastModified())
            }
            .sortedWith(compareBy<Entry> { !it.directory }.thenBy { it.name.lowercase() })
    }

    fun mkdir(path: String, name: String): Boolean {
        if (!validName(name) || resolve(path)?.isDirectory != true) return false
        val child = resolve("$path/$name") ?: return false
        return !child.exists() && child.mkdir()
    }

    fun rename(path: String, name: String): Boolean {
        val parent = parent(path) ?: return false
        if (!validName(name)) return false
        val from = resolve(path) ?: return false
        val to = resolve("$parent/$name") ?: return false
        return from.exists() && !to.exists() && from.renameTo(to)
    }

    // Empty directories only; never recursively delete through the browser.
    fun delete(path: String): Boolean = parent(path) != null && resolve(path)?.delete() == true
}
