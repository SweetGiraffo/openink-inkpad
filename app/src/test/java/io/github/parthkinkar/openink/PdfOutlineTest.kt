package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.OutlineEntry
import io.github.parthkinkar.openink.canvas.PdfLinkFile
import io.github.parthkinkar.openink.canvas.PdfOutline
import io.github.parthkinkar.openink.export.PdfJoiner
import io.github.parthkinkar.openink.model.Page
import io.github.parthkinkar.openink.model.PageStyle
import io.github.parthkinkar.openink.model.PdfBackground
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class PdfOutlineTest {
    private fun b(s: String) = s.toByteArray(Charsets.ISO_8859_1)

    private fun pdf(vararg objects: String): File {
        val out = ByteArrayOutputStream()
        out.write(b("%PDF-1.4\n"))
        val at = objects.mapIndexed { i, o -> out.size().also { out.write(b("${i + 1} 0 obj\n$o\nendobj\n")) } }
        val start = out.size()
        out.write(b("xref\n0 ${at.size + 1}\n0000000000 65535 f \n" + at.joinToString("") { "%010d 00000 n \n".format(it) }))
        out.write(b("trailer\n<</Size ${at.size + 1}/Root 1 0 R>>\nstartxref\n$start\n%%EOF\n"))
        return File.createTempFile("outline", ".pdf").apply { deleteOnExit(); writeBytes(out.toByteArray()) }
    }

    private val book = arrayOf(
        "<</Type /Catalog/Pages 2 0 R/Outlines 6 0 R/Dests<</two[4 0 R/XYZ 0 700 0]>>>>",
        "<</Type /Pages/Kids [3 0 R 4 0 R 5 0 R]/Count 3/MediaBox [0 0 600 800]>>",
        "<</Type /Page/Parent 2 0 R>>", "<</Type /Page/Parent 2 0 R>>", "<</Type /Page/Parent 2 0 R>>",
        "<</First 7 0 R/Last 10 0 R>>",
        "<</Title (One \\(a\\)\\n b \\200)/Dest [3 0 R/Fit]/First 8 0 R/Next 9 0 R>>",
        "<</Title <FEFF00DC0062006503B1>/A<</S/GoTo/D(two)>>/Next 7 0 R>>", // leads back to its parent
        "<</Title (Web)/A<</S/URI/URI(https://example.com)>>/Next 10 0 R>>",
        "<</Title (\u00ef\u00bb\u00bfEnd\u00c3\u00a9)/Dest [5 0 R/FitH 300]>>",
    )

    @Test fun readsTitlesPlacesAndLevels() = PdfLinkFile(pdf(*book)).use { file ->
        assertEquals(
            listOf(
                OutlineEntry("One (a) b \u2022", 0, null, listOf(OutlineEntry("\u00dcbe\u03b1", 1, 100f))),
                OutlineEntry("Web", -1, null),
                OutlineEntry("End\u00e9", 2, 500f),
            ),
            file.outline(),
        )
    }

    @Test fun noOutlineOrUnreadable() {
        val plain = pdf("<</Type /Catalog/Pages 2 0 R>>", "<</Type /Pages/Kids [3 0 R]/Count 1/MediaBox [0 0 600 800]>>", "<</Type /Page/Parent 2 0 R>>")
        assertTrue(PdfLinkFile(plain).use { it.outline() }.isEmpty())
        assertTrue(PdfOutline.of(File("/nowhere.pdf")).isEmpty())
    }

    private val tree = listOf(
        OutlineEntry("Intro", 0, null),
        OutlineEntry("Kernels", 2, 50f, listOf(OutlineEntry("Dual form", 2, 400f), OutlineEntry("Gaussian kernel", 4, 10f, listOf(OutlineEntry("Proof", 5, 0f))))),
        OutlineEntry("Index", 8, null),
    )

    @Test fun entriesOfDeletedPages() {
        // Page 2 is gone, everything after it moved up by one.
        val left = PdfOutline.placed(tree) { if (it == 2) -1 else if (it > 2) it - 1 else it }
        assertEquals(listOf("Intro", "Kernels", "Index"), left.map { it.title })
        assertEquals(3, left[1].page); assertEquals(10f, left[1].y)
        assertEquals(listOf("Gaussian kernel"), left[1].children.map { it.title })
        assertTrue(PdfOutline.placed(tree) { -1 }.isEmpty())
    }

    @Test fun severalPdfsAndPagesWithoutOne() {
        val file = pdf(*book)
        val other = File(file.parentFile, "x" + file.name).apply { deleteOnExit(); writeBytes(file.readBytes()) }
        fun page(f: File, i: Int) = Page("$i${f.name}", PageStyle(), PdfBackground(f.name, i))
        val out = PdfOutline.ofPages(file.parentFile!!, listOf(page(other, 2), null, page(file, 1), Page("n", PageStyle()), page(file, 0), page(file, 0)))
        assertEquals(listOf("End\u00e9" to 0, "One (a) b \u2022" to 4), out.map { it.title to it.page })
        assertEquals(2, out[1].children.single().page)
    }

    @Test fun whereTheReaderIs() {
        val rows = PdfOutline.rows(tree)
        fun at(page: Int, y: Float) = rows.getOrNull(PdfOutline.current(rows, page, y))?.title
        assertEquals("Intro", at(2, 20f)); assertEquals("Kernels", at(2, 50f)); assertEquals("Dual form", at(3, 0f))
        assertEquals("Proof", at(7, 700f)); assertEquals("Index", at(8, 0f))
        val proof = rows.first { it.title == "Proof" }.id
        val open = PdfOutline.openAt(rows, proof)
        assertEquals(listOf("Intro", "Kernels", "Dual form", "Gaussian kernel", "Proof", "Index"), PdfOutline.visible(rows, open).map { it.title })
        // Folded away: the chapter it is in stands for it.
        val folded = PdfOutline.visible(rows, open - 1)
        assertEquals(listOf("Intro", "Kernels", "Index"), folded.map { it.title })
        assertEquals(1, PdfOutline.currentShown(rows, folded, proof))
        assertEquals("Kernels › Gaussian kernel", PdfOutline.path(rows, proof))
        // The book's title around everything is always open.
        assertEquals(setOf(0), PdfOutline.openAt(PdfOutline.rows(listOf(OutlineEntry("Book", 3, null, tree))), -1))
    }

    @Test fun bookmarksAmongTheChapters() {
        val rows = PdfOutline.rows(tree)
        val marks = listOf(2 to "Mine", 6 to "Exam")
        assertEquals(listOf("Intro", "Kernels", "Mine", "Exam", "Index"), PdfOutline.lines(PdfOutline.visible(rows, emptySet()), marks).map { it.title })
        assertEquals(
            listOf("Intro", "Kernels", "Dual form", "Mine", "Gaussian kernel", "Exam", "Index"),
            PdfOutline.lines(PdfOutline.visible(rows, setOf(1)), marks).map { it.title },
        )
        assertEquals(listOf("First", "Index"), PdfOutline.lines(rows.takeLast(1), listOf(0 to "First")).map { it.title })
        assertTrue(PdfOutline.matches("Gaussian kernel", " KER gau ")); assertTrue(!PdfOutline.matches("Gaussian kernel", "dual"))
    }

    @Test fun exportedPdfKeepsIt() {
        val part = pdf(
            "<</Type /Catalog\n/Pages 2 0 R>>",
            "<</Type /Pages\n/Count 3\n/Kids [3 0 R 6 0 R]>>",
            "<</Type /Pages\n/Parent 2 0 R\n/Count 2\n/Kids [4 0 R 5 0 R]>>",
            "<</Type /Page\n/MediaBox [0 0 600 800]\n/Parent 3 0 R>>", "<</Type /Page\n/MediaBox [0 0 600 800]\n/Parent 3 0 R>>",
            "<</Type /Page\n/MediaBox [0 0 300 400]\n/Parent 2 0 R>>",
        )
        val outline = listOf(
            OutlineEntry("\u00dcber (α)", 1, 100f, listOf(OutlineEntry("a", 2, 30f, listOf(OutlineEntry("deep", 2, 40f))), OutlineEntry("b", 4, null))),
            OutlineEntry("Last", 5, 390f),
        )
        val out = File.createTempFile("joined", ".pdf").apply { deleteOnExit() }
        out.outputStream().use { PdfJoiner.join(listOf(part, part), it, outline) }
        PdfLinkFile(out).use { assertEquals(6, it.pageCount); assertEquals(outline, it.outline()) }
        // Windows keeps the first PDF mapped after its channel closes.
        val plain = File.createTempFile("joined-plain", ".pdf").apply { deleteOnExit() }
        plain.outputStream().use { PdfJoiner.join(listOf(part, part), it) }
        PdfLinkFile(plain).use { assertTrue(it.outline().isEmpty()) }
    }

    /** Set OPENINK_PDFS to a folder to list what is found in real files. */
    @Test fun realFiles() {
        val dir = File(System.getenv("OPENINK_PDFS") ?: return)
        dir.listFiles().orEmpty().filter { it.name.endsWith(".pdf") }.sorted().forEach { f ->
            val t = System.nanoTime()
            val line = runCatching {
                val rows = PdfOutline.rows(PdfLinkFile(f).use { it.outline() })
                "entries ${rows.size} levels ${(rows.maxOfOrNull { it.depth } ?: -1) + 1} nowhere ${rows.count { it.page < 0 }}  " + rows.take(5).joinToString(" | ") { "${it.title} -> ${it.page} y${it.y}" }
            }.getOrElse { "FAILED ${it.message}" }
            println("OUTLINE ${f.name}: $line ${(System.nanoTime() - t) / 1_000_000} ms")
        }
    }

    @Test fun namesTheChapterNotTheSmallestSection() {
        val book = listOf(
            OutlineEntry("Intro", 0, null),
            OutlineEntry("Kernels", 2, 50f, listOf(OutlineEntry("Gaussian kernel", 4, 10f, listOf(OutlineEntry("Proof", 5, 0f))))),
        )
        fun at(entries: List<OutlineEntry>, page: Int): String? = PdfOutline.rows(entries).let { PdfOutline.chapter(it, PdfOutline.current(it, page, 100f))?.title }
        assertEquals("Intro", at(book, 1))
        assertEquals("Kernels", at(book, 5))
        // The book's title around everything isn't a chapter.
        assertEquals("Kernels", at(listOf(OutlineEntry("The book", 0, null, book)), 5))
        assertEquals(null, at(emptyList(), 5))
    }
}
