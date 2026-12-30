package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.folder.*
import io.github.parthkinkar.openink.ui.markdownPreview
import java.io.File
import java.io.OutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MarkdownTest {
    @get:Rule val directory = TemporaryFolder()
    private val tree = object : FolderTree {
        override val rootId = ""
        override fun list(folder: String) = directory.root.listFiles()!!.map {
            TreeItem(it.name, it.name, it.isDirectory, it.length())
        }
        override fun createFile(parent: String, name: String, write: (OutputStream) -> Unit): String {
            directory.newFile(name).outputStream().use(write)
            return name
        }
        override fun read(id: String) = File(directory.root, id).inputStream()
        override fun createFolder(parent: String, name: String) = error("unexpected")
        override fun rename(id: String, name: String) = error("unexpected")
        override fun move(id: String, from: String, to: String) = error("unexpected")
        override fun delete(id: String) = error("unexpected")
    }

    private fun save(id: String?, title: String, old: String, body: String) =
        tree.saveMarkdown(id, title, old, body) { key, bytes -> File(directory.root, key).writeBytes(bytes) }

    @Test fun roundTrip() {
        val body = "# हाँ\n\n**Café** ✍\n"
        val id = save(null, " Hello.MD ", "", body)
        assertEquals("Hello.md", id)
        assertEquals(body, readMarkdown(tree.read(id)))
        save(id, id, body, "abc")
        assertEquals("abc", readMarkdown(tree.read(id)))
        directory.newFile("other.txt")
        directory.newFolder("folder.md")
        assertEquals(listOf("Hello.md"), tree.markdownNotes().map { it.name })
    }

    @Test fun refusesDuplicateAndOutsideChanges() {
        val id = save(null, "One", "", "original")
        assertTrue(runCatching { save(null, "one.md", "", "different") }.isFailure)
        assertTrue(runCatching { save(id, id, "old", "different") }.isFailure)
        assertEquals("original", readMarkdown(tree.read(id)))
    }

    @Test fun invalidNamesAndEncoding() {
        for (title in listOf("", ".md", "..", "../a", "a\\b", "a\nb"))
            assertTrue(runCatching { markdownName(title) }.isFailure)
        assertTrue(runCatching { readMarkdown(byteArrayOf(-1).inputStream()) }.isFailure)
    }

    @Test fun preview() {
        val text = "# Title\n- **bold** and *italic*\n```\n**literal**\n```"
        assertEquals("Title\n• bold and italic\n**literal**\n", markdownPreview(text).text)
    }
}
