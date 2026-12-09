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
