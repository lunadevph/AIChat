package com.android5.ai

import android.util.Base64
import java.io.File
import java.security.MessageDigest

internal object ReplyImages {
    private val embedded = Regex("""(?<=\()data:image/(png|jpe?g|webp|gif|svg\+xml|avif);base64,([A-Za-z0-9+/=]+)(?=\))""", RegexOption.IGNORE_CASE)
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
            val file = if (File(path).isAbsolute) File(path) else File(workspace, path)
            val resolved = runCatching { file.canonicalFile }.getOrNull()
            if (resolved != null && resolved.path.startsWith(workspace.absolutePath + File.separator) && resolved.isFile)
                match.groupValues[1] + android.net.Uri.fromFile(resolved) + ")"
            else match.value
        }
    }

    // Keep generated binary images outside the conversation database and subsequent API requests.
    fun materialize(text: String, directory: File): String = embedded.replace(text) { match ->
        val bytes = try { Base64.decode(match.groupValues[2], Base64.DEFAULT) }
            catch (_: IllegalArgumentException) { return@replace match.value }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val ext = match.groupValues[1].lowercase().substringBefore('+')
        directory.mkdirs()
        val file = File(directory, "$hash.$ext")
        if (!file.exists()) {
            val temp = File.createTempFile("image-", ".tmp", directory)
            try {
                temp.writeBytes(bytes)
                check(temp.renameTo(file) || file.exists()) { "Could not save reply image" }
            } finally { temp.delete() }
        }
        android.net.Uri.fromFile(file).toString()
    }
}
