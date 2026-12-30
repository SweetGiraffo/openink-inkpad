package io.github.parthkinkar.openink.marks

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A box in region (page or canvas) coordinates. */
data class MarkBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    val centerY get() = (top + bottom) / 2
    fun union(o: MarkBox) = MarkBox(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))
}

/** One highlighter stroke: [path] is the box around the middle of its line, [size] its width, [at] when it was drawn (0 = unknown). */
data class HighlightStroke(val path: MarkBox, val size: Float, val argb: Int, val at: Long) {
    /** The box of the ink itself. */
    val box get() = MarkBox(path.left - size / 2, path.top - size / 2, path.right + size / 2, path.bottom + size / 2)
}

/** A word on the page; [line] counts the lines of its text. */
data class MarkWord(val text: String, val box: MarkBox, val line: Int)

/** The kinds of entry in the list of highlights, notes and bookmarks. */
enum class MarkKind { HIGHLIGHT, NOTE, BOOKMARK }

/**
 * One entry of the list. [page] is 1-based, null on the infinite canvas. [text] is null while it's
 * still being read and empty when there is none. [rgb] is its colour (null for bookmarks); [at] is
 * when it was made (0 = before Inkpad kept that).
 */
data class MarkEntry(
    val id: String,
    val kind: MarkKind,
    val page: Int?,
    val box: MarkBox?,
    val rgb: Int?,
    val text: String?,
    val at: Long,
    /** The passage a linked note is about; empty without one. */
    val quote: String = "",
)

/** Which highlighter strokes belong to one passage, and which words they cover. */
object Highlights {
    /** Strokes drawn further apart in time than this aren't one passage. */
    private const val TOGETHER_MS = 120_000L

    /**
     * The strokes of one page (or canvas) as passages: lists of indices into [strokes], top to
     * bottom. A passage is a run of lines in one colour that reads on from line to line.
     */
    fun group(strokes: List<HighlightStroke>): List<List<Int>> {
        val parent = IntArray(strokes.size) { it }
        fun root(i: Int): Int { var r = i; while (parent[r] != r) r = parent[r]; return r }
        val order = strokes.indices.sortedBy { strokes[it].path.centerY }
        val tallest = strokes.maxOfOrNull { it.box.height } ?: 0f
        for (a in order.indices) for (b in a + 1 until order.size) {
            val upper = strokes[order[a]]
            val lower = strokes[order[b]]
            if (lower.path.centerY - upper.path.centerY > tallest * NEXT_LINE) break
            if (belong(upper, lower)) parent[root(order[a])] = root(order[b])
        }
        return strokes.indices.groupBy(::root).values
            .sortedWith(compareBy({ g -> g.minOf { strokes[it].box.top } }, { g -> g.minOf { strokes[it].box.left } }))
    }

    /** How many stroke heights below a line the next line of its passage can be. */
    private const val NEXT_LINE = 2.4f

    private fun belong(upper: HighlightStroke, lower: HighlightStroke): Boolean {
        if (upper.argb != lower.argb) return false
        val dated = upper.at != 0L && lower.at != 0L
        if (dated && abs(upper.at - lower.at) > TOGETHER_MS) return false
        val a = upper.box
        val b = lower.box
        val apart = b.centerY - a.centerY
        val sameAction = dated && upper.at == lower.at
        if (apart < 0.6f * min(a.height, b.height)) {
            val gap = max(a.left - b.right, b.left - a.right)
            return sameAction || gap <= 1.5f * max(a.height, b.height)
        }
        if (apart > NEXT_LINE * max(a.height, b.height)) return false
        // The text goes on: the upper line runs to the right edge, the lower one starts at the left.
        val slack = max(a.height, b.height)
        return sameAction || (a.right >= b.right - slack && b.left <= a.left + slack)
    }

    /** The words of one text (in reading order) that [strokes] cover, as running text; empty if none. */
    fun textUnder(strokes: List<HighlightStroke>, words: List<MarkWord>): String {
        if (words.isEmpty()) return ""
        val covered = sortedSetOf<Int>()
        for (s in strokes) {
            val reach = s.size / 4 // the ends of a stroke are round
            val hits = words.indices.filter { i ->
                val w = words[i].box
                val across = min(w.right, s.path.right + reach) - max(w.left, s.path.left - reach)
                across >= 0.5f * w.width && w.centerY >= s.path.top - 0.6f * w.height && w.centerY <= s.path.bottom + 0.6f * w.height
            }
            if (hits.isEmpty()) continue
            val height = hits.map { words[it].box.height }.sorted()[hits.size / 2]
            if (s.path.height < height) {
                // Drawn along one line: that line only, however thick the ink.
                val line = hits.groupBy { words[it].line }.minBy { (_, l) -> abs(l.map { words[it].box.centerY }.average() - s.path.centerY) }.key
                covered += hits.filter { words[it].line == line }
            } else covered += hits
        }
        return buildString {
            var last = -1
            for (i in covered) {
                val word = words[i].text
                when {
                    last < 0 -> {}
                    i > last + 1 -> append(" … ")
                    // A word divided at the end of a line.
                    words[i].line != words[last].line && length > 1 && this[length - 1] == '-' && this[length - 2].isLetter() && word.first().isLowerCase() -> setLength(length - 1)
                    else -> append(' ')
                }
                append(word)
                last = i
            }
        }
    }
}

/** Filtering, sorting and writing out the list (pure, unit-tested). */
object MarkList {
    /**
     * The entries to show: of [kinds] and [colors] (empty = all) whose text has every word of
     * [query], in page order or newest first (entries without a date last).
     */
    fun shown(entries: List<MarkEntry>, kinds: Set<MarkKind>, colors: Set<Int>, query: String, newest: Boolean): List<MarkEntry> {
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        val found = entries.filter { e ->
            (kinds.isEmpty() || e.kind in kinds) && (colors.isEmpty() || e.rgb in colors) &&
                (e.text.orEmpty() + "\n" + e.quote).lowercase().let { t -> words.all { it in t } }
        }
        val place = compareBy<MarkEntry>({ it.page ?: 0 }, { it.kind != MarkKind.BOOKMARK }, { it.box?.top ?: 0f }, { it.box?.left ?: 0f })
        return found.sortedWith(if (newest) compareByDescending<MarkEntry> { it.at }.then(place) else place)
    }

    /** The colours in the list, most used first. */
    fun colors(entries: List<MarkEntry>): List<Int> =
        entries.mapNotNull { it.rgb }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

    /** [entries] as text to copy or share: in page order under a line per page, newest first with the page after each. */
    fun summary(title: String, entries: List<MarkEntry>, newest: Boolean): String = buildString {
        append(title.trim().ifEmpty { "Notes" }).append("\n")
        fun line(e: MarkEntry) = when (e.kind) {
            MarkKind.HIGHLIGHT -> if (e.text.isNullOrBlank()) "Highlight (no text)" else "\"${flat(e.text)}\""
            MarkKind.NOTE -> "Note" + (if (e.quote.isBlank()) "" else " on \"${flat(e.quote)}\"") + if (e.text.isNullOrBlank()) " (no text)" else ": ${flat(e.text)}"
            MarkKind.BOOKMARK -> if (e.text.isNullOrBlank()) "Bookmark" else "Bookmark: ${flat(e.text)}"
        }
        if (newest || entries.all { it.page == null }) {
            append("\n")
            for (e in entries) append("- ").append(line(e)).append(e.page?.let { " (page $it)" }.orEmpty()).append("\n")
            return@buildString
        }
        for ((page, onPage) in entries.groupBy { it.page }) {
            append("\nPage $page")
            onPage.firstOrNull { it.kind == MarkKind.BOOKMARK }?.let { append(" (bookmarked").append(if (it.text.isNullOrBlank()) ")" else ": ${flat(it.text)})") }
            append("\n")
            for (e in onPage) if (e.kind != MarkKind.BOOKMARK) append("- ").append(line(e)).append("\n")
        }
    }.trimEnd() + "\n"

    private fun flat(text: String) = text.trim().replace(Regex("\\s*\\n\\s*"), " / ")
}
