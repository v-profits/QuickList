package com.semenenko.quicklist.util

data class ParsedItem(
    val title: String,
    val priority: Int = 0,
    val done: Boolean = false
)

/**
 * Turns free text into items. Examples:
 *  "milk, bread, eggs"      -> 3 items
 *  "2 milk" / "milk x2"     -> kept as written
 *  "call mom!"              -> high priority
 *
 * Also understands lists copied from messengers or shared by QuickList itself:
 *  "☐ Milk — 2", "✓ Bread", "- eggs", "• eggs", "[ ] eggs", "[x] eggs", "1. eggs"
 */
object QuickParser {
    // ✓ ✔ ☑ ✅ [x]
    private val doneMarker = Regex("^(?:\u2713|\u2714\uFE0F?|\u2611\uFE0F?|\u2705|\\[[xXхХ]\\])\\s*")

    // ☐ ⬜ □ 🔲 [ ]  and  - • * · ▪ ● ○ ‣ – —  and  1.  1)
    private val openMarker = Regex(
        "^(?:\u2610|\u2B1C|\u25A1|\uD83D\uDD32|\\[\\s?\\])\\s*" +
                "|^(?:[-\u2022*\u00B7\u25AA\u25CF\u25CB\u2023\u2013\u2014]|\\d+[.)])\\s+"
    )

    /** Quick-add input: items separated by comma, semicolon or new line. */
    fun parseAll(text: String): List<ParsedItem> =
        text.split('\n', ',', ';').map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { parseOne(it) }

    /**
     * Pasted or shared text. If it has several lines, one item per line is assumed
     * (commas stay part of the name); a plain header line is skipped.
     */
    fun parseShared(text: String): List<ParsedItem> {
        val lines = text.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        if (lines.size == 1) return parseAll(lines[0])
        val first = lines[0]
        val dropHeader = !hasMarker(first) && (first.endsWith(":") || lines.drop(1).any { hasMarker(it) })
        val body = if (dropHeader) lines.drop(1) else lines
        return body.mapNotNull { parseOne(it) }
    }

    private fun hasMarker(s: String) = doneMarker.containsMatchIn(s) || openMarker.containsMatchIn(s)

    fun parseOne(raw: String): ParsedItem? {
        var s = raw.trim()
        var done = false

        val dm = doneMarker.find(s)
        if (dm != null) {
            done = true
            s = s.substring(dm.range.last + 1).trim()
        } else {
            val om = openMarker.find(s)
            if (om != null) s = s.substring(om.range.last + 1).trim()
        }

        var priority = 0
        if (s.endsWith("!")) {
            priority = 2
            s = s.trimEnd('!').trim()
        }
        if (s.isEmpty()) return null

        s = s.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        if (s.isEmpty()) return null
        return ParsedItem(s, priority, done)
    }
}
