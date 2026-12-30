package io.github.parthkinkar.openink.folder

import java.io.ByteArrayOutputStream
import java.io.InputStream

internal fun markdownName(title: String): String {
    val clean = title.trim()
    val stem = if (clean.endsWith(".md", true)) clean.dropLast(3).trimEnd() else clean
    require(stem.isNotEmpty() && !stem.startsWith('.') && stem.none { it == '/' || it == '\\' || it.isISOControl() }) {
        "Enter a note name without slashes or a leading dot."
    }
    return "$stem.md"
}

internal fun FolderTree.markdownNotes() = list(rootId)
    .filter { !it.folder && it.name.endsWith(".md", true) }
    .sortedBy { it.name.lowercase() }

internal fun readMarkdown(input: InputStream): String = input.use {
    val data = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = it.read(buffer)
        if (count < 0) break
        require(data.size() + count <= MAX_BYTES) { "This note exceeds the 2 MB editor limit." }
        data.write(buffer, 0, count)
    }
    data.toByteArray().decodeToString(throwOnInvalidSequence = true)
}

private const val MAX_BYTES = 2 * 1024 * 1024

internal fun FolderTree.saveMarkdown(id: String?, name: String, original: String, text: String,
                                     replace: (String, ByteArray) -> Unit): String {
    val bytes = text.toByteArray()
    require(bytes.size <= MAX_BYTES) { "This note exceeds the 2 MB editor limit." }
    if (id == null) {
        val file = markdownName(name)
        require(markdownNotes().none { it.name.equals(file, true) }) { "That note already exists. Choose another name." }
        return createFile(rootId, file) { it.write(bytes) }
    }
    check(readMarkdown(read(id)) == original) { "The file changed outside Inkpad. Save a copy to keep both versions." }
    replace(id, bytes)
    return id
}
