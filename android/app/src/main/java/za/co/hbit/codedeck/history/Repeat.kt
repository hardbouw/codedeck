package za.co.hbit.codedeck.history

/** Where a history item came from. [key] is what is stored. */
enum class Source(val key: String) {
    CAMERA("camera"),
    IMAGE("image"),
    GENERATED("generated");

    companion object {
        fun fromKey(key: String): Source = entries.firstOrNull { it.key == key } ?: CAMERA
    }
}

/** Scanning the newest item again within this time doesn't add a second row. */
const val REPEAT_WINDOW_MS = 5_000L

fun isRepeat(newestFormat: String?, newestRaw: String?, newestTime: Long, format: String, raw: String, now: Long): Boolean =
    newestFormat == format && newestRaw == raw && now - newestTime in 0 until REPEAT_WINDOW_MS
