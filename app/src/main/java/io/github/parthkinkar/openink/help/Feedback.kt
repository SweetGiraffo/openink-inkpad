package io.github.parthkinkar.openink.help

import java.net.URLEncoder

/**
 * The addresses "Report a bug" and "Suggest a feature" open in the browser. The details are filled in
 * through the address; nothing is sent until the person presses Submit there.
 */
object Feedback {
    enum class Kind { BUG, FEATURE }

    /** What Inkpad fills in. [tablet] and [android] only go into bug reports. */
    data class Details(val version: String, val tablet: String, val android: String, val words: String = "")

    private const val FORM = "https://tally.so/r/dblWNN"
    private const val ISSUES = "https://github.com/Parth-Kinkar/openink/issues/new"

    /** The names are the form's hidden fields: they must stay exactly these. */
    fun form(kind: Kind, d: Details): String = FORM + query(
        when (kind) {
            Kind.BUG -> listOf("kind" to "Bug", "version" to d.version, "tablet" to d.tablet, "android" to d.android)
            Kind.FEATURE -> listOf("kind" to "Feature", "version" to d.version, "words" to d.words.trim())
        },
    )

    fun gitHub(kind: Kind, d: Details): String = ISSUES + query(
        when (kind) {
            Kind.BUG -> listOf(
                "body" to "**What went wrong?**\n\n\n**What were you doing just before it happened?**\n\n\n---\nOpenink ${d.version}, ${d.tablet}, Android ${d.android}",
            )
            Kind.FEATURE -> listOf(
                "title" to d.words.trim(),
                "body" to "**What should Inkpad do?**\n\n\n**What would you use it for?**\n\n\n---\nInkpad ${d.version}",
            )
        },
    )

    /** What is filled in, for people to read before they open either one. */
    fun filledIn(kind: Kind, d: Details): String = when (kind) {
        Kind.BUG -> "Inkpad ${d.version}, ${d.tablet}, Android ${d.android}"
        Kind.FEATURE -> "Inkpad ${d.version}" + if (d.words.isBlank()) "" else " and your words “${d.words.trim()}”"
    }

    private fun query(values: List<Pair<String, String>>) = values.filter { it.second.isNotEmpty() }
        .joinToString("&", "?") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8").replace("+", "%20") }
}
