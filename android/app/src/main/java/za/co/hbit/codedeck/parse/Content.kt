package za.co.hbit.codedeck.parse

/** What a code holds. [csv] is the stable English word used in exported files and the database. */
enum class ContentType(val csv: String) {
    URL("link"),
    WIFI("wifi"),
    CONTACT("contact"),
    PHONE("phone"),
    SMS("sms"),
    EMAIL("email"),
    GEO("location"),
    PRODUCT("product"),
    ISBN("isbn"),
    URI("other link"),
    TEXT("text"),
}

enum class WifiSecurity { OPEN, WEP, WPA, SAE, OTHER }

sealed interface Content {
    val type: ContentType

    /** One line that identifies the item in a list. Never includes a Wi-Fi password. */
    val summary: String

    /** An http or https link. */
    data class Url(
        /** What is handed to the browser. */
        val open: String,
        /** The full link as shown to the user, with any hidden characters made visible. */
        val display: String,
        /** Where the host sits inside [display], so it can be emphasised. */
        val hostStart: Int,
        val hostEnd: Int,
        val unicodeHost: String,
        val asciiHost: String,
        /** The host has non-ASCII or punycode parts, so it may imitate another name. */
        val international: Boolean,
        /** There is a "name@" part before the real host. */
        val userInfo: Boolean,
        val hiddenCharacters: Boolean,
    ) : Content {
        override val type get() = ContentType.URL
        override val summary get() = display
    }

    data class Wifi(
        val ssid: String,
        val password: String,
        val security: WifiSecurity,
        /** The security text from the code, for the [WifiSecurity.OTHER] case. */
        val securityName: String,
        val hidden: Boolean,
    ) : Content {
        override val type get() = ContentType.WIFI
        override val summary get() = ssid
    }

    data class Contact(
        val name: String,
        val phones: List<String> = emptyList(),
        val emails: List<String> = emptyList(),
        val organisation: String = "",
        val title: String = "",
        val addresses: List<String> = emptyList(),
        val urls: List<String> = emptyList(),
        val note: String = "",
    ) : Content {
        override val type get() = ContentType.CONTACT
        override val summary
            get() = name.ifEmpty { organisation.ifEmpty { phones.firstOrNull() ?: emails.firstOrNull() ?: "" } }
    }

    data class Phone(val number: String) : Content {
        override val type get() = ContentType.PHONE
        override val summary get() = number
    }

    data class Sms(val number: String, val body: String) : Content {
        override val type get() = ContentType.SMS
        override val summary get() = number
    }

    data class Email(val to: String, val subject: String, val body: String) : Content {
        override val type get() = ContentType.EMAIL
        override val summary get() = to
    }

    data class Geo(val latitude: String, val longitude: String, val query: String, val uri: String) : Content {
        override val type get() = ContentType.GEO
        override val summary get() = query.ifEmpty { "$latitude, $longitude" }
    }

    data class Product(val code: String, val isbn: Boolean) : Content {
        override val type get() = if (isbn) ContentType.ISBN else ContentType.PRODUCT
        override val summary get() = code
    }

    /** A link with some other scheme. Shown as text, opened only on request. */
    data class OtherUri(val uri: String, val scheme: String) : Content {
        override val type get() = ContentType.URI
        override val summary get() = uri
    }

    data class Text(val text: String) : Content {
        override val type get() = ContentType.TEXT
        override val summary get() = text
    }
}
