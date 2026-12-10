package za.co.hbit.codedeck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import za.co.hbit.codedeck.parse.CodeFormat
import za.co.hbit.codedeck.parse.Content
import za.co.hbit.codedeck.parse.ContentType
import za.co.hbit.codedeck.parse.Punycode
import za.co.hbit.codedeck.parse.WifiSecurity
import za.co.hbit.codedeck.parse.parseContent

class ContentParserTest {
    private fun qr(raw: String) = parseContent(raw, CodeFormat.QR)
    private inline fun <reified T : Content> parsed(raw: String): T {
        val content = qr(raw)
        assertTrue("$raw gave $content", content is T)
        return content as T
    }

    private fun host(url: Content.Url) = url.display.substring(url.hostStart, url.hostEnd)

    @Test fun plainUrl() {
        val url = parsed<Content.Url>("https://example.com/a?b=c#d")
        assertEquals("example.com", host(url))
        assertEquals("https://example.com/a?b=c#d", url.display)
        assertEquals("https://example.com/a?b=c#d", url.open)
        assertFalse(url.international)
        assertFalse(url.userInfo)
        assertFalse(url.hiddenCharacters)
    }

    @Test fun upperCaseSchemeIsLoweredForOpening() {
        val url = parsed<Content.Url>("HTTPS://EXAMPLE.COM/PATH")
        assertEquals("https://EXAMPLE.COM/PATH", url.open)
        assertEquals("EXAMPLE.COM", host(url))
        assertEquals("example.com", url.asciiHost)
    }

    @Test fun userInfoDoesNotHideTheRealHost() {
        val url = parsed<Content.Url>("https://google.com@evil.example/login")
        assertEquals("evil.example", host(url))
        assertTrue(url.userInfo)
    }

    @Test fun backslashEndsTheHostAsInABrowser() {
        val url = parsed<Content.Url>("https://evil.example\\@google.com/x")
        assertEquals("evil.example", host(url))
        assertEquals("https://evil.example/@google.com/x", url.open)
    }

    @Test fun portIsNotPartOfTheHost() {
        assertEquals("example.com", host(parsed<Content.Url>("http://example.com:8080/x")))
        assertEquals("[::1]", host(parsed<Content.Url>("http://[::1]:8080/")))
    }

    @Test fun nonAsciiHostShowsBothFormsAndIsFlagged() {
        // The "а" is Cyrillic.
        val url = parsed<Content.Url>("https://аpple.com/")
        assertTrue(url.international)
        assertEquals("xn--pple-43d.com", url.asciiHost)
        assertEquals("аpple.com", url.unicodeHost)
    }

    @Test fun punycodeHostIsDecodedAndFlagged() {
        val url = parsed<Content.Url>("https://xn--bcher-kva.example/")
        assertTrue(url.international)
        assertEquals("bücher.example", url.unicodeHost)
        assertEquals("xn--bcher-kva.example", url.asciiHost)
    }

    @Test fun punycodeFollowsBrowsersForSharpS() {
        assertEquals("xn--fa-hia.de", Punycode.hostToAscii("faß.de"))
        assertEquals("faß.de", Punycode.hostToUnicode("xn--fa-hia.de"))
    }

    @Test fun percentEncodedHostIsFlagged() {
        val url = parsed<Content.Url>("https://%65vil.example/")
        assertTrue(url.international)
        assertEquals("evil.example", url.asciiHost)
    }

    @Test fun hiddenCharactersAreShownAndFlagged() {
        val url = parsed<Content.Url>("https://example.com/‮gpj.exe")
        assertTrue(url.hiddenCharacters)
        assertTrue(url.display.contains("⟨U+202E⟩"))
        assertEquals("example.com", host(url))
    }

    @Test fun otherSchemesAreNotUrls() {
        val other = parsed<Content.OtherUri>("market://details?id=x")
        assertEquals("market", other.scheme)
        assertEquals(ContentType.URI, other.type)
        parsed<Content.OtherUri>("ftp://example.com/file")
    }

    @Test fun ordinaryTextIsText() {
        parsed<Content.Text>("Hello world")
        parsed<Content.Text>("Note: bring milk")
        parsed<Content.Text>("12:30")
        parsed<Content.Text>("www.example.com")
        parsed<Content.Text>("https://")
        parsed<Content.Text>("")
    }

    @Test fun wifiWithEscapes() {
        val wifi = parsed<Content.Wifi>("""WIFI:T:WPA;S:My\;Net\,\:1;P:pa\\ss\"word;;""")
        assertEquals("My;Net,:1", wifi.ssid)
        assertEquals("pa\\ss\"word", wifi.password)
        assertEquals(WifiSecurity.WPA, wifi.security)
        assertFalse(wifi.hidden)
        assertFalse("summary must not leak the password", wifi.summary.contains("word"))
    }

    @Test fun wifiHiddenSaeAndNopass() {
        val hidden = parsed<Content.Wifi>("WIFI:S:cellar;T:SAE;P:secret123;H:true;;")
        assertTrue(hidden.hidden)
        assertEquals(WifiSecurity.SAE, hidden.security)

        val open = parsed<Content.Wifi>("WIFI:T:nopass;S:Cafe;;")
        assertEquals(WifiSecurity.OPEN, open.security)
        assertEquals("", open.password)

        assertEquals(WifiSecurity.OPEN, parsed<Content.Wifi>("WIFI:S:Cafe;;").security)
        assertEquals(WifiSecurity.WEP, parsed<Content.Wifi>("wifi:T:WEP;S:old;P:abcde;;").security)
        assertEquals(WifiSecurity.OTHER, parsed<Content.Wifi>("WIFI:T:WPA2-EAP;S:corp;;").security)
    }

    @Test fun wifiQuotedValueLosesItsQuotes() {
        assertEquals("ABCD", parsed<Content.Wifi>("""WIFI:T:WPA;S:"ABCD";P:12345678;;""").ssid)
    }

    @Test fun wifiWithoutNameIsText() {
        parsed<Content.Text>("WIFI:T:WPA;P:12345678;;")
    }

    @Test fun vcard() {
        val raw = listOf(
            "BEGIN:VCARD",
            "VERSION:3.0",
            "N:Botha;Anna;;Dr;",
            "FN:Dr Anna Botha",
            "ORG:Acme\\, Inc;Sales",
            "TITLE:Manager",
            "item1.TEL;TYPE=CELL:+27 82 123 4567",
            "TEL;TYPE=WORK:012 345 6789",
            "EMAIL:anna@example.com",
            "ADR;TYPE=WORK:;;1 Main Road;Pretoria;;0001;South Africa",
            "URL:https://example.com",
            "NOTE:Line one\\nLine two",
            " continued",
            "END:VCARD",
        ).joinToString("\r\n")
        val contact = parsed<Content.Contact>(raw)
        assertEquals("Dr Anna Botha", contact.name)
        assertEquals(listOf("+27 82 123 4567", "012 345 6789"), contact.phones)
        assertEquals(listOf("anna@example.com"), contact.emails)
        assertEquals("Acme, Inc, Sales", contact.organisation)
        assertEquals("Manager", contact.title)
        assertEquals(listOf("1 Main Road, Pretoria, 0001, South Africa"), contact.addresses)
        assertEquals("Line one\nLine twocontinued", contact.note)
    }

    @Test fun vcardWithoutFnAndWithQuotedPrintable() {
        val raw = "BEGIN:VCARD\nVERSION:2.1\nN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:M=C3=BCller;J=\n=C3=BCrgen\nEND:VCARD"
        assertEquals("Jürgen Müller", parsed<Content.Contact>(raw).name)
    }

    @Test fun mecard() {
        val contact = parsed<Content.Contact>("MECARD:N:Botha,Anna;TEL:0821234567;EMAIL:a@example.com;ADR:,,1 Main,Pretoria;;")
        assertEquals("Anna Botha", contact.name)
        assertEquals(listOf("0821234567"), contact.phones)
        assertEquals(listOf("a@example.com"), contact.emails)
        assertEquals(listOf("1 Main, Pretoria"), contact.addresses)
    }

    @Test fun phoneSmsAndEmail() {
        assertEquals("+27821234567", parsed<Content.Phone>("tel:+27821234567").number)

        val sms = parsed<Content.Sms>("SMSTO:+27821234567:Hello: there")
        assertEquals("+27821234567", sms.number)
        assertEquals("Hello: there", sms.body)
        assertEquals("Hi you", parsed<Content.Sms>("sms:0821234567?body=Hi%20you").body)

        val mail = parsed<Content.Email>("mailto:a@example.com?subject=Hi%20there&body=One+two")
        assertEquals("a@example.com", mail.to)
        assertEquals("Hi there", mail.subject)
        assertEquals("One+two", mail.body)

        val matmsg = parsed<Content.Email>("MATMSG:TO:b@example.com;SUB:Order;BODY:Two${'\\'}; please;;")
        assertEquals("b@example.com", matmsg.to)
        assertEquals("Order", matmsg.subject)
        assertEquals("Two; please", matmsg.body)
    }

    @Test fun geo() {
        val geo = parsed<Content.Geo>("geo:-25.7479,28.2293?q=Union+Buildings")
        assertEquals("-25.7479", geo.latitude)
        assertEquals("28.2293", geo.longitude)
        assertEquals("Union Buildings", geo.query)
        assertEquals("geo:-25.7479,28.2293?q=Union+Buildings", geo.uri)
        // Not coordinates: falls through to "some other link".
        parsed<Content.OtherUri>("geo:abc,def")
    }

    @Test fun productsAndIsbn() {
        val product = parseContent("6001234567890", CodeFormat.EAN_13)
        assertEquals(ContentType.PRODUCT, product.type)
        assertEquals(ContentType.ISBN, parseContent("9780306406157", CodeFormat.EAN_13).type)
        assertEquals(ContentType.ISBN, parseContent("9791234567896", CodeFormat.EAN_13).type)
        assertEquals(ContentType.PRODUCT, parseContent("036000291452", CodeFormat.UPC_A).type)
        assertEquals(ContentType.PRODUCT, parseContent("96385074", CodeFormat.EAN_8).type)
        // The same digits in a QR code are just text.
        assertEquals(ContentType.TEXT, qr("9780306406157").type)
        assertEquals(ContentType.TEXT, parseContent("ABC-123", CodeFormat.CODE_128).type)
    }

    @Test fun brokenPunycodeIsNotACrash() {
        // The decoder's sum used to wrap round to a negative code point and throw.
        for (label in listOf("h316146o", "99999999999a", "zzzzzzzzzzzzz", "-", "a-")) {
            Punycode.decode(label)
            qr("http://xn--$label/")
        }
        val url = parsed<Content.Url>("http://xn--h316146o/")
        assertEquals("xn--h316146o", url.unicodeHost)
    }

    @Test fun punycodeThatDecodesToPlainAsciiIsNotShownDecoded() {
        val url = parsed<Content.Url>("https://xn--google-.com/")
        assertEquals("xn--google-.com", url.unicodeHost)
        assertTrue(url.international)
    }

    @Test fun realPunycodeIsStillDecoded() {
        assertEquals("аррӏе.com", Punycode.hostToUnicode("xn--80ak6aa92e.com"))
    }

    @Test fun wifiPasswordIsMaskedHoweverItIsSpaced() {
        for (raw in listOf("WIFI:S:Home;P :hunter22;;", "WIFI:S:Home; p:hunter22;;", "WIFI:P:hunter22;S:Home;;")) {
            val masked = za.co.hbit.codedeck.parse.maskWifiPassword(raw)
            assertFalse(masked, masked.contains("hunter22"))
        }
    }

    @Test fun schemesThatRunCodeAreJustText() {
        for (raw in listOf("javascript:alert(1)", "JavaScript:alert(1)", "data:text/html,hi", "file:///sdcard/x", "intent://x#Intent;end")) {
            assertEquals(raw, ContentType.TEXT, qr(raw).type)
        }
        assertEquals(ContentType.URI, qr("ftp://files.example.com/a.txt").type)
    }
}
