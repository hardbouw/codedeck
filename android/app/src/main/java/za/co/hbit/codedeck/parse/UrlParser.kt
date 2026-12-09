package za.co.hbit.codedeck.parse

/**
 * Takes an http(s) link apart the way a browser does, so the host that is emphasised is the host
 * that would really be visited.
 */
object UrlParser {
    fun parse(text: String): Content.Url? {
        // Browsers drop tabs and line breaks from anywhere inside a link.
        val clean = text.filterNot { it == '\t' || it == '\n' || it == '\r' }
        val colon = clean.indexOf(':')
        if (colon < 0) return null
        val scheme = clean.substring(0, colon).lowercase()
        if (scheme != "http" && scheme != "https") return null

        // For http and https a backslash counts as a slash, and extra slashes are skipped.
        var start = colon + 1
        while (start < clean.length && (clean[start] == '/' || clean[start] == '\\')) start++
        var end = start
        while (end < clean.length && clean[end] !in "/\\?#") end++

        val authority = clean.substring(start, end)
        val at = authority.lastIndexOf('@')
        val hostPort = authority.substring(at + 1)
        val hostText = if (hostPort.startsWith("[")) {
            hostPort.substring(0, hostPort.indexOf(']').let { if (it < 0) hostPort.length else it + 1 })
        } else {
            val port = hostPort.lastIndexOf(':')
            if (port >= 0 && hostPort.substring(port + 1).all { it in '0'..'9' }) hostPort.substring(0, port) else hostPort
        }
        if (hostText.isEmpty() || hostText.any { it == ' ' }) return null

        val decoded = Chars.percentDecode(hostText)
        val ascii = Punycode.hostToAscii(decoded)
        val unicode = Punycode.hostToUnicode(ascii)
        val hostStart = start + at + 1
        val hostEnd = hostStart + hostText.length

        val before = Chars.visible(clean.substring(0, hostStart))
        val host = Chars.visible(hostText)
        val after = Chars.visible(clean.substring(hostEnd))

        // Hand the browser the same reading of the link that was used above.
        val tail = clean.substring(end)
        val queryAt = tail.indexOfFirst { it == '?' || it == '#' }.let { if (it < 0) tail.length else it }
        val open = "$scheme://" + authority.replace(" ", "%20") +
            tail.substring(0, queryAt).replace('\\', '/') + tail.substring(queryAt)

        return Content.Url(
            open = open,
            display = before + host + after,
            hostStart = before.length,
            hostEnd = before.length + host.length,
            unicodeHost = Chars.visible(unicode),
            asciiHost = Chars.visible(ascii),
            international = hostText.any { it.code > 127 } || '%' in hostText ||
                ascii.split('.').any { it.startsWith("xn--") },
            userInfo = at >= 0,
            hiddenCharacters = clean != text || text.any(Chars::isHidden),
        )
    }
}
