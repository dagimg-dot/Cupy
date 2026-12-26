package dev.cupy.app.history

/** What a text is, for its card to be drawn as that. */
sealed interface Body {
    data class Words(val text: String) : Body

    /** A code, an account, a telephone number: something to read off at a glance. */
    data class Number(val text: String) : Body

    data class Link(val site: String, val rest: String) : Body

    data class Code(val text: String) : Body
}

/** Enough for the lines that show. Laying out all of a book would take a second. */
private const val SHOWN = 400

private val number = Regex("""([A-Z]{1,3}-)?\+?\d[\d -]{2,22}""")
private val link = Regex("""https?://(?:[^/?#\s]*@)?(?:www\.)?([^/?#\s]+)(\S*)""", RegexOption.IGNORE_CASE)

fun bodyOf(text: String): Body {
    val start = text.trim().take(SHOWN)
    if (number.matches(start)) return Body.Number(start)
    link.matchEntire(start)?.let { return Body.Link(it.groupValues[1], it.groupValues[2].takeIf { rest -> rest != "/" }.orEmpty()) }

    // From the first line's own indent, which `trim` took away.
    val lines = text.trimEnd().lines().dropWhile(String::isBlank).joinToString("\n").take(SHOWN).lines()
    val built = lines.count { line -> line.startsWith("  ") || line.startsWith("\t") || "{};)>,".any { line.trimEnd().endsWith(it) } }
    if (lines.size > 1 && built * 2 >= lines.size && start.any { it in "{};=<>" }) return Body.Code(lines.joinToString("\n").trimIndent())

    return Body.Words(start)
}
