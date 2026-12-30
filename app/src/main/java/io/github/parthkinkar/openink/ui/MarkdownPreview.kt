package io.github.parthkinkar.openink.ui

import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp

private val heading = Regex("^(#{1,6}) +(.+)")
private val listItem = Regex("^( *)([-*+]) +")
private val token = Regex("""`([^`]+)`|\*\*([^*]+)\*\*|\*([^*]+)\*|\[([^\]]+)\]\([^)]+\)""")

/** Read-only preview of common Markdown. Never fetch embedded images or interpret HTML. */
internal fun markdownPreview(text: String): AnnotatedString = buildAnnotatedString {
    var fenced = false
    val code = SpanStyle(fontFamily = FontFamily.Monospace)
    for (line in text.lineSequence()) {
        if (line.startsWith("```")) {
            fenced = !fenced
            continue
        }
        if (fenced) {
            withStyle(code) { appendLine(line) }
            continue
        }
        val title = heading.matchEntire(line)
        val body = title?.groupValues?.get(2) ?: line.replaceFirst(listItem, "$1• ")
            .replaceFirst(Regex("^> "), "│ ")
        if (title != null) pushStyle(SpanStyle(fontWeight = FontWeight.Bold,
            fontSize = (29 - 2 * title.groupValues[1].length).sp))
        var cursor = 0
        for (match in token.findAll(body)) {
            append(body.substring(cursor, match.range.first))
            val group = (1..4).first { match.groups[it] != null }
            val style = when (group) {
                1 -> code
                2 -> SpanStyle(fontWeight = FontWeight.Bold)
                3 -> SpanStyle(fontStyle = FontStyle.Italic)
                else -> SpanStyle(textDecoration = TextDecoration.Underline)
            }
            withStyle(style) { append(match.groupValues[group]) }
            cursor = match.range.last + 1
        }
        appendLine(body.substring(cursor))
        if (title != null) pop()
    }
}
