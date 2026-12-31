package com.aitken.field

/**
 * Minimal RFC 4180 reading and writing for the small text files the field map exchanges with
 * the PC. A quoted field may hold commas and doubled quotes (pandas writes those whenever a
 * note has a comma); a quoted field spanning lines is not supported, since nothing we read
 * writes one.
 */
internal object Csv {

    /** Lines of [text] without a leading BOM, CRLF or blank lines. Pairs are (1-based line number, line). */
    fun lines(text: String): List<Pair<Int, String>> =
        text.removePrefix("\uFEFF").split('\n').mapIndexedNotNull { i, raw ->
            val line = raw.removeSuffix("\r")
            if (line.isBlank()) null else (i + 1) to line
        }

    fun split(line: String): List<String> {
        val out = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                quoted && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { field.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { out.add(field.toString()); field.clear() }
                else -> field.append(c)
            }
            i++
        }
        out.add(field.toString())
        return out
    }

    fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value

    /** Column name → index, for files whose writer may reorder columns. */
    fun header(line: String): Map<String, Int> =
        split(line).mapIndexed { i, name -> name.trim().lowercase() to i }.toMap()
}
