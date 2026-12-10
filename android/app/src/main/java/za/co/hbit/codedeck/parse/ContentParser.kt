package za.co.hbit.codedeck.parse

import za.co.hbit.codedeck.parse.Chars.percentDecode
import za.co.hbit.codedeck.parse.Chars.splitEscaped
import za.co.hbit.codedeck.parse.Chars.unescape
import za.co.hbit.codedeck.parse.Chars.visible

/**
 * Works out what a scanned value is. Used for new scans and for history items alike, so both
 * get the same actions. Anything not recognised is plain text.
 */
fun parseContent(raw: String, format: CodeFormat): Content = try {
    parseOrThrow(raw, format)
} catch (_: RuntimeException) {
    Content.Text(raw)
}

private fun parseOrThrow(raw: String, format: CodeFormat): Content {
    val text = raw.trim { it <= ' ' }
    if (format.isProduct && text.isNotEmpty() && text.all { it in '0'..'9' }) {
        val isbn = format == CodeFormat.EAN_13 && text.length == 13 && (text.startsWith("978") || text.startsWith("979"))
        return Content.Product(text, isbn)
    }
    val upper = text.take(16).uppercase()
    val parsed: Content? = when {
        upper.startsWith("WIFI:") -> parseWifi(text.substring(5))
        upper.startsWith("BEGIN:VCARD") -> VCard.parse(text)
        upper.startsWith("MECARD:") -> parseMeCard(text.substring(7))
        upper.startsWith("MATMSG:") -> parseMatMsg(text.substring(7))
        upper.startsWith("HTTP:") || upper.startsWith("HTTPS:") -> UrlParser.parse(text)
        upper.startsWith("MAILTO:") -> parseMailto(text.substring(7))
        upper.startsWith("TEL:") -> parsePhone(text.substring(4))
        upper.startsWith("SMSTO:") || upper.startsWith("MMSTO:") -> parseSms(text.substring(6))
        upper.startsWith("SMS:") || upper.startsWith("MMS:") -> parseSms(text.substring(4))
        upper.startsWith("GEO:") -> parseGeo(text)
        else -> null
    }
    return parsed ?: parseOtherUri(text) ?: Content.Text(raw)
}

/** `scheme:something` with no spaces anywhere. "Note: hello" and "12:30" are ordinary text. */
private val OTHER_URI = Regex("^([A-Za-z][A-Za-z0-9+.-]+):\\S+$")

private fun parseOtherUri(text: String): Content.OtherUri? {
    val match = OTHER_URI.matchEntire(text) ?: return null
    val scheme = match.groupValues[1].lowercase()
    // A broken http link must not slip through here and look like something else.
    // Nor are broken Wi-Fi, contact or message codes links.
    if (scheme in setOf("http", "https", "wifi", "mecard", "matmsg")) return null
    // Schemes that run code or reach files are never offered to other apps: they stay plain text.
    if (scheme in setOf("javascript", "vbscript", "data", "file", "content", "intent", "android-app")) return null
    return Content.OtherUri(text, scheme)
}

/** Fields of `WIFI:`, `MECARD:` and `MATMSG:` codes: `KEY:value;` with backslash escapes. */
private fun fields(body: String): List<Pair<String, String>> = splitEscaped(body, ';').mapNotNull { field ->
    val parts = splitEscaped(field, ':', limit = 2)
    if (parts.size < 2) null else parts[0].trim().uppercase() to parts[1]
}

private fun parseWifi(body: String): Content.Wifi? {
    val values = fields(body).toMap()
    // Quotes round a value mean "take this literally, not as hex". Escaped quotes are content.
    fun value(key: String): String {
        val v = values[key] ?: return ""
        val quoted = v.length >= 2 && v.first() == '"' && v.last() == '"' &&
            v.dropLast(1).takeLastWhile { it == '\\' }.length % 2 == 0
        return unescape(if (quoted) v.substring(1, v.length - 1) else v)
    }
    val ssid = value("S")
    if (ssid.isEmpty()) return null
    val password = value("P")
    val type = value("T").trim()
    val security = when (type.uppercase()) {
        "NOPASS" -> WifiSecurity.OPEN
        "" -> if (password.isEmpty()) WifiSecurity.OPEN else WifiSecurity.WPA
        "WPA", "WPA2", "WPA/WPA2" -> WifiSecurity.WPA
        "SAE", "WPA3" -> WifiSecurity.SAE
        "WEP" -> WifiSecurity.WEP
        else -> WifiSecurity.OTHER
    }
    return Content.Wifi(
        ssid = ssid,
        password = if (security == WifiSecurity.OPEN) "" else password,
        security = security,
        securityName = type,
        hidden = value("H").trim().equals("true", ignoreCase = true),
    )
}

private fun parseMeCard(body: String): Content.Contact? {
    val values = fields(body)
    fun all(key: String) = values.filter { it.first == key }.map { unescape(it.second).trim() }.filter { it.isNotEmpty() }
    // MECARD writes names as "Last,First"; an escaped comma is part of the name.
    val name = values.firstOrNull { it.first == "N" }?.second?.let { n ->
        splitEscaped(n, ',').map { unescape(it).trim() }.filter { it.isNotEmpty() }.reversed().joinToString(" ")
    }.orEmpty()
    val contact = Content.Contact(
        name = name,
        phones = all("TEL"),
        emails = all("EMAIL"),
        organisation = all("ORG").firstOrNull().orEmpty(),
        title = all("TITLE").firstOrNull().orEmpty(),
        addresses = values.filter { it.first == "ADR" }.map { address ->
            splitEscaped(address.second, ',').map { unescape(it).trim() }.filter { it.isNotEmpty() }.joinToString(", ")
        }.filter { it.isNotEmpty() },
        urls = all("URL"),
        note = all("NOTE").joinToString("\n"),
    )
    return contact.takeIf { it.summary.isNotEmpty() }
}

private fun parseMatMsg(body: String): Content.Email? {
    val values = fields(body).toMap()
    val to = unescape(values["TO"].orEmpty()).trim()
    val subject = unescape(values["SUB"].orEmpty())
    val message = unescape(values["BODY"].orEmpty())
    if (to.isEmpty() && subject.isEmpty() && message.isEmpty()) return null
    return Content.Email(to, subject, message)
}

private fun query(text: String): List<Pair<String, String>> = text.split('&').mapNotNull {
    val parts = it.split('=', limit = 2)
    if (parts.size < 2) null else parts[0].lowercase() to percentDecode(parts[1])
}

private fun parseMailto(rest: String): Content.Email? {
    val params = query(rest.substringAfter('?', ""))
    val to = (listOf(percentDecode(rest.substringBefore('?'))) + params.filter { it.first == "to" }.map { it.second })
        .filter { it.isNotBlank() }.joinToString(", ")
    val subject = params.firstOrNull { it.first == "subject" }?.second.orEmpty()
    val body = params.firstOrNull { it.first == "body" }?.second.orEmpty()
    if (to.isEmpty() && subject.isEmpty() && body.isEmpty()) return null
    return Content.Email(to, subject, body)
}

private fun parsePhone(rest: String): Content.Phone? =
    percentDecode(rest).trim().takeIf { it.isNotEmpty() }?.let { Content.Phone(it) }

/** Both `sms:+27…?body=hi` and `SMSTO:+27…:hi`. */
private fun parseSms(rest: String): Content.Sms? {
    val cut = rest.indexOfFirst { it == ':' || it == '?' }
    val number = percentDecode(if (cut < 0) rest else rest.substring(0, cut)).trim()
    if (number.isEmpty()) return null
    val body = when {
        cut < 0 -> ""
        rest[cut] == '?' -> query(rest.substring(cut + 1)).firstOrNull { it.first == "body" }?.second.orEmpty()
        else -> rest.substring(cut + 1)
    }
    return Content.Sms(number, body)
}

private val NUMBER = Regex("^[+-]?\\d+(\\.\\d+)?$")

private fun parseGeo(text: String): Content.Geo? {
    val rest = text.substring(4)
    val coordinates = rest.substringBefore('?').substringBefore(';').split(',')
    if (coordinates.size < 2) return null
    val latitude = coordinates[0].trim()
    val longitude = coordinates[1].trim()
    if (!NUMBER.matches(latitude) || !NUMBER.matches(longitude)) return null
    if (latitude.toDouble() !in -90.0..90.0 || longitude.toDouble() !in -180.0..180.0) return null
    val q = query(rest.substringAfter('?', "").replace('+', ' ')).firstOrNull { it.first == "q" }?.second.orEmpty()
    return Content.Geo(latitude, longitude, visible(q), "geo:$rest")
}
