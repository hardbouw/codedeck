package za.co.hbit.codedeck.generate

import za.co.hbit.codedeck.parse.CodeFormat
import za.co.hbit.codedeck.parse.WifiSecurity
import za.co.hbit.codedeck.parse.Writers

enum class GenerateKind { TEXT, URL, WIFI, CONTACT, CODE_128, EAN_13 }

/** What is typed on the Generate screen. */
data class GenerateForm(
    val kind: GenerateKind = GenerateKind.TEXT,
    val text: String = "",
    val url: String = "https://",
    val ssid: String = "",
    val password: String = "",
    val security: WifiSecurity = WifiSecurity.WPA,
    val hidden: Boolean = false,
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val company: String = "",
    val website: String = "",
    val code128: String = "",
    val ean: String = "",
)

/** A made code and the value a scanner will read from it. */
class Generated(val symbol: Symbol, val value: String, val format: CodeFormat)

/** What phones accept: WPA and WPA3 take 8–63 characters or 64 hex digits; WEP 5 or 13, or 10 or 26 hex. */
fun wifiPasswordWorks(security: WifiSecurity, password: String): Boolean {
    val hex = password.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    val ascii = password.all { it.code in 32..126 }
    return when (security) {
        WifiSecurity.OPEN -> true
        WifiSecurity.WEP -> (ascii && password.length in setOf(5, 13)) || (hex && password.length in setOf(10, 26))
        else -> (ascii && password.length in 8..63) || (hex && password.length == 64)
    }
}

/** Throws [GenerateException] when the form can't be turned into a code. */
fun generate(form: GenerateForm): Generated {
    fun empty(): Nothing = throw GenerateException(GenerateError.EMPTY)
    fun qr(value: String) = Generated(CodeWriter.qr(value), value, CodeFormat.QR)
    return when (form.kind) {
        GenerateKind.TEXT -> qr(form.text)
        GenerateKind.URL -> {
            val url = form.url.trim()
            if (url.isEmpty() || url.equals("https://", ignoreCase = true) || url.equals("http://", ignoreCase = true)) empty()
            qr(url)
        }
        GenerateKind.WIFI -> {
            if (form.ssid.isEmpty()) empty()
            if (form.security != WifiSecurity.OPEN) {
                if (form.password.isEmpty()) empty()
                if (!wifiPasswordWorks(form.security, form.password)) throw GenerateException(GenerateError.WIFI_PASSWORD)
            }
            qr(Writers.wifi(form.ssid, form.password, form.security, form.hidden))
        }
        GenerateKind.CONTACT -> {
            if (listOf(form.name, form.phone, form.email, form.company, form.website).all { it.isBlank() }) empty()
            qr(Writers.vcard(form.name, form.phone, form.email, form.company, form.website))
        }
        GenerateKind.CODE_128 -> Generated(CodeWriter.code128(form.code128), form.code128, CodeFormat.CODE_128)
        GenerateKind.EAN_13 -> {
            val digits = CodeWriter.ean13Digits(form.ean)
            Generated(CodeWriter.ean13(digits), digits, CodeFormat.EAN_13)
        }
    }
}
