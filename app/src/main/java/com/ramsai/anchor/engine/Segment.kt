package com.ramsai.anchor.engine

// Cut the document into numbered clauses once, so findings can cite a clause
// rather than a character offset.

data class Clause(
    val id: String,
    val number: String?,
    val title: String,
    val text: String,
    val start: Int,
    val index: Int
) {
    val label: String
        get() = when {
            number != null -> if (title.isNotEmpty()) "$number $title" else number
            title.isNotEmpty() -> title
            else -> "Clause ${index + 1}"
        }
}

private val HEADING = listOf(
    // 1.  |  1.1  |  1.1.2  |  12.3.4.5
    Regex("""^\s*(\d+(?:\.\d+)*)\.?\s+(.{0,120})$"""),
    // Section 4 | SECTION 4.2 | Clause 7 | Article IX
    Regex("""^\s*(?:section|clause|article)\s+([\dIVXLC]+(?:\.\d+)*)\.?[\s:-]*(.{0,120})$""", RegexOption.IGNORE_CASE),
    // (a) | (iv)
    Regex("""^\s*\(([a-z]{1,3}|[ivxlc]{1,6})\)\s+(.{0,120})$""", RegexOption.IGNORE_CASE)
)

// Do not reject a heading for being long. Contracts put the whole paragraph on
// the numbered line. Rejecting by length merged 7.2 into 7.1 and threw off every
// citation after it.
private const val MAX_HEADING_LEN = 140
private val NUMBERED = Regex("""^\s*(\d+(?:\.\d+)*)\.?\s+(\S.*)$""")
private const val TITLE_CHARS = 70
private val ALL_CAPS = Regex("""^[A-Z][A-Z\s&,'()-]{4,}$""")

private data class Head(val number: String?, val title: String)

private fun headingOf(line: String): Head? {
    val trimmed = line.trim()
    if (trimmed.isEmpty()) return null

    NUMBERED.find(trimmed)?.let { m ->
        val rest = m.groupValues[2]
        val title = if (rest.length > TITLE_CHARS) {
            rest.take(TITLE_CHARS).replace(Regex("""\s+\S*$"""), "") + "…"
        } else rest
        return Head(m.groupValues[1], title.trim())
    }

    if (trimmed.length > MAX_HEADING_LEN) return null
    for (re in HEADING) {
        re.find(trimmed)?.let { m ->
            return Head(m.groupValues[1], m.groupValues.getOrElse(2) { "" }.trim())
        }
    }
    // ALL CAPS lines are headings in most contract drafting styles.
    if (ALL_CAPS.matches(trimmed) && trimmed.split(Regex("""\s+""")).size <= 10) {
        return Head(null, trimmed)
    }
    return null
}

private class Building(val number: String?, val title: String, val start: Int) {
    val lines = mutableListOf<String>()
}

fun segment(text: String): List<Clause> {
    val normalised = text.replace(Regex("""\r\n?"""), "\n")
    val lines = normalised.split("\n")

    val built = mutableListOf<Clause>()
    var current: Building? = null
    var offset = 0

    fun push() {
        val c = current ?: return
        val body = c.lines.joinToString("\n").trim()
        if (body.isNotEmpty()) {
            built.add(
                Clause(
                    id = "c${built.size + 1}",
                    number = c.number,
                    title = c.title,
                    text = body,
                    start = c.start,
                    index = built.size
                )
            )
        }
        current = null
    }

    for (line in lines) {
        val head = headingOf(line)
        if (head != null) {
            push()
            current = Building(head.number, head.title, offset).also { it.lines.add(line) }
        } else if (current != null) {
            current!!.lines.add(line)
        } else {
            // Preamble before the first heading still needs to be citable.
            current = Building(null, "Preamble", offset).also { it.lines.add(line) }
        }
        offset += line.length + 1
    }
    push()

    return built
}

// Window around the match, trimmed on word boundaries.
fun quoteAround(clauseText: String, matchIndex: Int, matchLength: Int, window: Int = 220): String {
    val start = maxOf(0, matchIndex - (window - matchLength) / 2)
    val end = minOf(clauseText.length, start + window)

    var slice = clauseText.substring(start, end)
    if (start > 0) {
        val cut = slice.indexOfFirst { it.isWhitespace() }
        if (cut > -1) slice = slice.substring(cut + 1)
    }
    if (end < clauseText.length) {
        val cut = slice.lastIndexOf(' ')
        if (cut > 40) slice = slice.substring(0, cut)
    }

    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < clauseText.length) "…" else ""
    return prefix + slice.replace(Regex("""\s+"""), " ").trim() + suffix
}
