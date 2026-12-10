package za.co.hbit.codedeck

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import za.co.hbit.codedeck.generate.CodeWriter
import za.co.hbit.codedeck.generate.GenerateError
import za.co.hbit.codedeck.generate.GenerateException
import za.co.hbit.codedeck.generate.Symbol
import za.co.hbit.codedeck.parse.CodeFormat
import za.co.hbit.codedeck.parse.Content
import za.co.hbit.codedeck.parse.Ean
import za.co.hbit.codedeck.parse.WifiSecurity
import za.co.hbit.codedeck.parse.Writers
import za.co.hbit.codedeck.parse.parseContent

/** What the app generates, ZXing's own reader must read back. */
class RoundTripTest {
    private fun decode(symbol: Symbol, format: BarcodeFormat): String {
        val scale = symbol.scale
        val width = symbol.width * scale
        val height = if (symbol.isLinear) width / 3 else symbol.height * scale
        val pixels = IntArray(width * height) { i ->
            val x = (i % width) / scale
            val y = if (symbol.isLinear) 0 else (i / width) / scale
            if (symbol.isDark(x, y)) 0x000000 else 0xFFFFFF
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(format),
            DecodeHintType.TRY_HARDER to true,
        )
        return MultiFormatReader().decode(bitmap, hints).text
    }

    @Test fun qr() {
        for (text in listOf("https://example.com/path?q=1", "Plain text", "Afrikaans: môre se wêreld €")) {
            assertEquals(text, decode(CodeWriter.qr(text), BarcodeFormat.QR_CODE))
        }
    }

    @Test fun imagesAreAtLeast1024Wide() {
        for (symbol in listOf(CodeWriter.qr("a"), CodeWriter.ean13("600123456789"), CodeWriter.code128("A"))) {
            assertTrue(symbol.width * symbol.scale >= 1024)
        }
    }

    @Test fun qrHasAQuietZone() {
        val symbol = CodeWriter.qr("quiet")
        for (i in 0 until symbol.width) for (edge in 0 until 4) {
            assertTrue(!symbol.isDark(i, edge) && !symbol.isDark(edge, i))
            assertTrue(!symbol.isDark(i, symbol.height - 1 - edge) && !symbol.isDark(symbol.width - 1 - edge, i))
        }
    }

    @Test fun ean13() {
        assertEquals("6001234567899", decode(CodeWriter.ean13("6001234567899"), BarcodeFormat.EAN_13))
        assertEquals("9780306406157", decode(CodeWriter.ean13("978030640615"), BarcodeFormat.EAN_13))
    }

    @Test fun code128() {
        for (text in listOf("CODEDECK-123", "12345678", "mixed Case ~!@#")) {
            assertEquals(text, decode(CodeWriter.code128(text), BarcodeFormat.CODE_128))
        }
    }

    @Test fun checkDigit() {
        assertEquals(7, Ean.checkDigit("978030640615"))
        assertEquals(1, Ean.checkDigit("400638133393"))
        assertEquals("4006381333931", CodeWriter.ean13Digits("400638133393"))
        assertEquals("4006381333931", CodeWriter.ean13Digits("4006381333931"))
    }

    private fun error(block: () -> Unit): GenerateError = assertThrows(GenerateException::class.java) { block() }.error

    @Test fun badInput() {
        assertEquals(GenerateError.EAN_CHECK, error { CodeWriter.ean13("4006381333932") })
        assertEquals(GenerateError.EAN_DIGITS, error { CodeWriter.ean13("12345") })
        assertEquals(GenerateError.EAN_DIGITS, error { CodeWriter.ean13("40063813339A") })
        assertEquals(GenerateError.EMPTY, error { CodeWriter.ean13("") })
        assertEquals(GenerateError.EMPTY, error { CodeWriter.qr("") })
        assertEquals(GenerateError.NOT_ASCII, error { CodeWriter.code128("môre") })
        assertEquals(GenerateError.TOO_LONG, error { CodeWriter.code128("a".repeat(81)) })
        assertEquals(GenerateError.TOO_LONG, error { CodeWriter.qr("a".repeat(5000)) })
    }

    @Test fun wifiWriterAndParserAgree() {
        val cases = listOf(
            Content.Wifi("Home", "secret123", WifiSecurity.WPA, "WPA", false),
            Content.Wifi("""a;b,c:d\e"f""", """p;,:\"w""", WifiSecurity.WPA, "WPA", true),
            Content.Wifi("ABCDEF", "12345678", WifiSecurity.SAE, "SAE", false),
            Content.Wifi("\"quoted\"", "\"also\"", WifiSecurity.WPA, "WPA", false),
            Content.Wifi("Café", "", WifiSecurity.OPEN, "nopass", false),
            Content.Wifi("old", "abcde", WifiSecurity.WEP, "WEP", false),
        )
        for (wifi in cases) {
            val text = Writers.wifi(wifi.ssid, wifi.password, wifi.security, wifi.hidden)
            val back = parseContent(decode(CodeWriter.qr(text), BarcodeFormat.QR_CODE), CodeFormat.QR)
            assertEquals(wifi, back)
        }
    }

    @Test fun contactWriterAndParserAgree() {
        val text = Writers.vcard("Anna Botha", "+27821234567", "anna@example.com", "Acme; Ltd", "https://example.com")
        val contact = parseContent(decode(CodeWriter.qr(text), BarcodeFormat.QR_CODE), CodeFormat.QR) as Content.Contact
        assertEquals("Anna Botha", contact.name)
        assertEquals(listOf("+27821234567"), contact.phones)
        assertEquals(listOf("anna@example.com"), contact.emails)
        assertEquals("Acme; Ltd", contact.organisation)
        assertEquals(listOf("https://example.com"), contact.urls)
    }

    @Test fun wifiPasswordsPhonesWouldRefuse() {
        val base = za.co.hbit.codedeck.generate.GenerateForm(kind = za.co.hbit.codedeck.generate.GenerateKind.WIFI, ssid = "Home")
        fun err(security: WifiSecurity, password: String) =
            runCatching { za.co.hbit.codedeck.generate.generate(base.copy(security = security, password = password)) }
                .exceptionOrNull()?.let { (it as GenerateException).error }
        assertEquals(GenerateError.WIFI_PASSWORD, err(WifiSecurity.WPA, "short"))
        assertEquals(GenerateError.WIFI_PASSWORD, err(WifiSecurity.SAE, "x".repeat(64)))
        assertEquals(GenerateError.WIFI_PASSWORD, err(WifiSecurity.WEP, "abcdef"))
        assertEquals(GenerateError.EMPTY, err(WifiSecurity.WPA, ""))
        assertEquals(null, err(WifiSecurity.WPA, "eight888"))
        assertEquals(null, err(WifiSecurity.WPA, "a".repeat(64).replace('a', 'f')))
        assertEquals(null, err(WifiSecurity.WEP, "abcde"))
        assertEquals(null, err(WifiSecurity.WEP, "0123456789"))
        assertEquals(null, err(WifiSecurity.OPEN, ""))
    }
}
