package za.co.hbit.codedeck.parse

/** Builds the text for the QR codes the app makes. */
object Writers {
    private const val SPECIAL = "\\" + ";,:\""

    private fun escape(value: String): String = buildString {
        for (c in value) {
            if (c in SPECIAL) append('\\')
            append(c)
        }
    }

    /** All-hex values are quoted so scanners don't read them as raw bytes. */
    private fun wifiValue(value: String): String {
        val hex = value.isNotEmpty() && value.length % 2 == 0 && value.all { Character.digit(it, 16) >= 0 }
        return if (hex) "\"$value\"" else escape(value)
    }

    fun wifi(ssid: String, password: String, security: WifiSecurity, hidden: Boolean): String = buildString {
        append("WIFI:T:")
        append(
            when (security) {
                WifiSecurity.OPEN -> "nopass"
                WifiSecurity.WEP -> "WEP"
                WifiSecurity.SAE -> "SAE"
                else -> "WPA"
            },
        )
        append(";S:").append(wifiValue(ssid))
        if (security != WifiSecurity.OPEN) append(";P:").append(wifiValue(password))
        if (hidden) append(";H:true")
        append(";;")
    }

    private fun vcardValue(value: String): String = value
        .replace("\\", "\\\\").replace(";", "\\" + ";").replace(",", "\\,")
        .replace("\r\n", "\\n").replace("\n", "\\n")

    fun vcard(name: String, phone: String, email: String, organisation: String, website: String): String {
        val full = name.trim()
        val family = if (' ' in full) full.substringAfterLast(' ') else ""
        val given = if (' ' in full) full.substringBeforeLast(' ') else full
        return buildList {
            add("BEGIN:VCARD")
            add("VERSION:3.0")
            add("N:${vcardValue(family)};${vcardValue(given)};;;")
            add("FN:${vcardValue(full.ifEmpty { organisation.trim() })}")
            if (organisation.isNotBlank()) add("ORG:${vcardValue(organisation.trim())}")
            if (phone.isNotBlank()) add("TEL:${vcardValue(phone.trim())}")
            if (email.isNotBlank()) add("EMAIL:${vcardValue(email.trim())}")
            if (website.isNotBlank()) add("URL:${vcardValue(website.trim())}")
            add("END:VCARD")
        }.joinToString("\r\n")
    }
}
