package za.co.hbit.codedeck.parse

/** Reads the parts of a vCard (2.1, 3.0 or 4.0) that a phone's contact form can take. */
object VCard {
    private class Line(val name: String, val params: List<String>, val value: String)

    fun parse(text: String): Content.Contact? {
        var formatted = ""
        var structured = ""
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        val addresses = mutableListOf<String>()
        val urls = mutableListOf<String>()
        val notes = mutableListOf<String>()
        var organisation = ""
        var title = ""

        for (line in lines(text)) {
            val value = line.value
            when (line.name) {
                "FN" -> formatted = unescape(value)
                // Family;Given;Middle;Prefix;Suffix
                "N" -> {
                    val p = Chars.splitEscaped(value, ';').map { unescape(it) }
                    structured = listOf(3, 1, 2, 0, 4).mapNotNull { p.getOrNull(it)?.ifBlank { null } }.joinToString(" ")
                }
                "TEL" -> unescape(value).removePrefix("tel:").let { if (it.isNotBlank()) phones += it }
                "EMAIL" -> unescape(value).let { if (it.isNotBlank()) emails += it }
                "ADR" -> Chars.splitEscaped(value, ';').map { unescape(it) }.filter { it.isNotBlank() }
                    .joinToString(", ").let { if (it.isNotBlank()) addresses += it }
                "URL" -> unescape(value).let { if (it.isNotBlank()) urls += it }
                "NOTE" -> unescape(value).let { if (it.isNotBlank()) notes += it }
                "ORG" -> organisation = Chars.splitEscaped(value, ';').map { unescape(it) }
                    .filter { it.isNotBlank() }.joinToString(", ")
                "TITLE" -> title = unescape(value)
            }
        }
        val contact = Content.Contact(
            name = formatted.ifBlank { structured }.trim(),
            phones = phones, emails = emails, organisation = organisation, title = title,
            addresses = addresses, urls = urls, note = notes.joinToString("\n"),
        )
        return contact.takeIf { it.summary.isNotEmpty() }
    }

    /** Joins folded and quoted-printable lines, then splits each into name, parameters and value. */
    private fun lines(text: String): List<Line> {
        val joined = mutableListOf<StringBuilder>()
        var softBreak = false
        for (raw in text.split('\n')) {
            val line = raw.trimEnd('\r')
            when {
                softBreak -> joined.last().append(line)
                (line.startsWith(" ") || line.startsWith("\t")) && joined.isNotEmpty() -> joined.last().append(line.substring(1))
                else -> joined += StringBuilder(line)
            }
            val current = joined.last()
            softBreak = current.endsWith("=") && current.toString().substringBefore(':').contains("QUOTED-PRINTABLE", ignoreCase = true)
            if (softBreak) current.setLength(current.length - 1)
        }
        return joined.mapNotNull { builder ->
            val line = builder.toString()
            val colon = line.indexOf(':')
            if (colon < 0) return@mapNotNull null
            val head = line.substring(0, colon).split(';')
            // "item1.TEL" is TEL with a group name in front.
            val name = head[0].substringAfterLast('.').trim().uppercase()
            val params = head.drop(1).map { it.uppercase() }
            var value = line.substring(colon + 1)
            if (params.any { it.endsWith("QUOTED-PRINTABLE") }) value = quotedPrintable(value)
            Line(name, params, value)
        }
    }

    private fun quotedPrintable(value: String): String = Chars.percentDecode(value.replace("%", "%25").replace('=', '%'))

    private fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                val next = value[i + 1]
                append(if (next == 'n' || next == 'N') '\n' else next)
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }.trim()
}
