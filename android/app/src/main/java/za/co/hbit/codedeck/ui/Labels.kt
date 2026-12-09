package za.co.hbit.codedeck.ui

import androidx.annotation.StringRes
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.history.Source
import za.co.hbit.codedeck.parse.ContentType

@get:StringRes
val ContentType.label: Int
    get() = when (this) {
        ContentType.URL -> R.string.type_link
        ContentType.WIFI -> R.string.type_wifi
        ContentType.CONTACT -> R.string.type_contact
        ContentType.PHONE -> R.string.type_phone
        ContentType.SMS -> R.string.type_sms
        ContentType.EMAIL -> R.string.type_email
        ContentType.GEO -> R.string.type_geo
        ContentType.PRODUCT -> R.string.type_product
        ContentType.ISBN -> R.string.type_isbn
        ContentType.URI -> R.string.type_uri
        ContentType.TEXT -> R.string.type_text
    }

@get:StringRes
val Source.label: Int
    get() = when (this) {
        Source.CAMERA -> R.string.source_camera
        Source.IMAGE -> R.string.source_image
        Source.GENERATED -> R.string.source_generated
    }
