package com.android5.ai

import android.util.Base64
import java.io.File
import java.security.MessageDigest

internal object ReplyImages {
    private val embedded = Regex("""(?<=\()data:image/(png|jpe?g|webp|gif|svg\+xml|avif);base64,([A-Za-z0-9+/=]+)(?=\))""", RegexOption.IGNORE_CASE)
    const val DIRECTORY = "reply-images"
    private val materializedName = Regex("""[0-9a-f]{64}\.(png|jpe?g|webp|gif|svg|avif)""")
    private val localMarkdown = Regex("""(!\[[^\]\n]*\]\()(file://[^\s()]+)\)""", RegexOption.IGNORE_CASE)
    private val direct = Regex("""(?im)^\s*(https?://[^\s<>]+\.(?:png|jpe?g|svg|webp|gif|avif)(?:[?#][^\s<>]*)?)\s*$""")

    fun markdown(url: String): String {
        if (!url.startsWith("https://") && !url.startsWith("http://") && !url.startsWith("data:image/")) return ""
        if (url.any { it == '<' || it == '>' || it.isWhitespace() }) return ""
        return "\n\n![](" + url.replace("(", "%28").replace(")", "%29") + ")\n\n"
    }

    private val workspaceImage = Regex("""(!\[[^\]\n]*\]\()([^():\s]+\.(?:png|jpe?g|svg|webp|gif|avif))\)""", RegexOption.IGNORE_CASE)

    fun displayText(text: String, workspace: File): String {
        val linked = direct.replace(text) { markdown(it.groupValues[1]) }
        return workspaceImage.replace(linked) { match ->
            val path = match.groupValues[2]
            val file = when {
                ManagedFiles.isWorkspace(path) -> ManagedFiles(workspace, null).resolve(path) ?: return@replace match.value
                File(path).isAbsolute -> File(path)
                else -> File(workspace, path)
            }
            val resolved = runCatching { file.canonicalFile }.getOrNull()
            if (resolved != null && resolved.path.startsWith(workspace.canonicalPath + File.separator) && resolved.isFile)
                match.groupValues[1] + android.net.Uri.fromFile(resolved) + ")"
            else match.value
        }
    }

    // Keep generated binary images outside the conversation database and subsequent API requests.
    fun materialize(text: String, directory: File): String = embedded.replace(text) { match ->
        val bytes = try { Base64.decode(match.groupValues[2], Base64.DEFAULT) }
            catch (_: IllegalArgumentException) { return@replace match.value }
        val ext = match.groupValues[1].lowercase().substringBefore('+')
        android.net.Uri.fromFile(writeMaterialized(bytes, ext, directory)).toString()
    }

    /** Only content-addressed, app-generated images are eligible for a backup. */
    fun backupReferences(text: String, directory: File): Map<String, File> =
        localMarkdown.findAll(text).mapNotNull { match ->
            val url = match.groupValues[2]
            val uri = android.net.Uri.parse(url)
            val candidate = uri.path?.let { path -> runCatching { File(path).canonicalFile }.getOrNull() }
            if (uri.scheme.equals("file", ignoreCase = true) &&
                uri.authority.isNullOrEmpty() && uri.query == null && uri.fragment == null &&
                candidate != null && candidate.parentFile == directory.canonicalFile &&
                materializedName.matches(candidate.name) && candidate.isFile) url to candidate
            else null
        }.toMap()

    /**
     * An imported key is only a label, never a path to read or write on disk.
     * Validate its type and hash; rebuild the filename inside our own directory.
     */
    fun restoreBackupImage(source: String, bytes: ByteArray, directory: File): String {
        val uri = android.net.Uri.parse(source)
        val name = requireNotNull(uri.lastPathSegment)
        require(uri.scheme.equals("file", ignoreCase = true) && uri.authority.isNullOrEmpty() &&
            uri.query == null && uri.fragment == null && materializedName.matches(name))
        require(name.substringBefore('.') == sha256(bytes)) { "Assistant image checksum mismatch" }
        return android.net.Uri.fromFile(writeMaterialized(bytes, name.substringAfter('.'), directory, repair = true)).toString()
    }

    /** Never retain another installation's local file paths in restored message markdown. */
    fun remapBackupImages(text: String, restored: Map<String, String>, omitted: String): String =
        localMarkdown.replace(text) { match ->
            restored[match.groupValues[2]]?.let { match.groupValues[1] + it + ")" } ?: omitted
        }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    private fun writeMaterialized(bytes: ByteArray, ext: String, directory: File, repair: Boolean = false): File {
        val name = "${sha256(bytes)}.$ext"
        require(materializedName.matches(name))
        directory.mkdirs()
        val file = File(directory, name)
        // Do not follow a planted symlink, even inside app-owned storage.
        require(file.canonicalFile.parentFile == directory.canonicalFile && file.canonicalFile.name == name)
        if (!file.exists()) {
            val temp = File.createTempFile("image-", ".tmp", directory)
            try {
                temp.writeBytes(bytes)
                check(temp.renameTo(file) || file.exists()) { "Could not save reply image" }
            } finally { temp.delete() }
        } else if (repair) {
            // A same-name file may have been partially corrupted. An atomic
            // replacement restores the exact bytes from the provider/backup.
            if (file.length() != bytes.size.toLong() || !file.readBytes().contentEquals(bytes)) {
                val temp = File.createTempFile("image-", ".tmp", directory)
                try {
                    temp.writeBytes(bytes)
                    check(temp.renameTo(file)) { "Could not repair reply image" }
                } finally { temp.delete() }
            }
        }
        return file
    }
}
