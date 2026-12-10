package za.co.hbit.codedeck.parse

/** Small text helpers shared by the parser and the writers. */
object Chars {
    /** Characters that are invisible or reorder text, and so can disguise what a code says. */
    fun isHidden(c: Char): Boolean =
        (c.code < 0x20 && c != '\n' && c != '\r' && c != '\t') ||
            c.code in 0x7F..0x9F || c.code == 0x00AD || c.code == 0x061C || c.code == 0x180E ||
            c.code in 0x200B..0x200F || c.code in 0x2028..0x202E ||
            c.code in 0x2060..0x2064 || c.code in 0x2066..0x206F || c.code == 0xFEFF

    /** [text] with hidden characters spelled out, e.g. ⟨U+202E⟩. */
    fun visible(text: String): String {
        if (text.none(::isHidden)) return text
        return buildString {
            for (c in text) {
                if (isHidden(c)) append("⟨U+").append(c.code.toString(16).uppercase().padStart(4, '0')).append('⟩')
                else append(c)
            }
        }
    }

    /** Decodes %XX as UTF-8. Anything that is not a valid escape is left as it is. */
    fun percentDecode(text: String): String {
        if ('%' !in text) return text
        val out = StringBuilder()
        val bytes = java.io.ByteArrayOutputStream()
        var i = 0
        fun flush() {
            if (bytes.size() > 0) {
                out.append(String(bytes.toByteArray(), Charsets.UTF_8))
                bytes.reset()
            }
        }
        while (i < text.length) {
            val c = text[i]
            val hi = if (c == '%' && i + 2 < text.length) Character.digit(text[i + 1], 16) else -1
            val lo = if (hi >= 0) Character.digit(text[i + 2], 16) else -1
            if (hi >= 0 && lo >= 0) {
                bytes.write(hi * 16 + lo)
                i += 3
            } else {
                flush()
                out.append(c)
                i++
            }
        }
        flush()
        return out.toString()
    }

    /** Splits on [separator], skipping separators escaped with a backslash. Escapes are kept. */
    fun splitEscaped(text: String, separator: Char, limit: Int = Int.MAX_VALUE): List<String> {
        val parts = mutableListOf<String>()
        val part = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                part.append(c).append(text[i + 1])
                i += 2
                continue
            }
            if (c == separator && parts.size < limit - 1) {
                parts += part.toString()
                part.clear()
            } else {
                part.append(c)
            }
            i++
        }
        parts += part.toString()
        return parts
    }

    /** Removes backslash escapes: `\x` becomes `x`. */
    fun unescape(text: String): String = buildString {
        var i = 0
        while (i < text.length) {
            if (text[i] == '\\' && i + 1 < text.length) i++
            append(text[i])
            i++
        }
    }
}

/** The text of a `WIFI:` code with the password replaced by dots. */
fun maskWifiPassword(raw: String): String {
    val start = raw.indexOf(':') + 1
    return raw.substring(0, start) + Chars.splitEscaped(raw.substring(start), ';').joinToString(";") {
        val parts = Chars.splitEscaped(it, ':', limit = 2)
        if (parts.size == 2 && parts[0].trim().equals("P", ignoreCase = true) && parts[1].isNotEmpty()) {
            parts[0] + ":••••••••"
        } else {
            it
        }
    }
}
