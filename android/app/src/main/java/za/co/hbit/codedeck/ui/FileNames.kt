package za.co.hbit.codedeck.ui

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** e.g. `CodeDeck batch 2026-12-09 21-05-07.csv`: sorts by date and is safe on any file system. */
fun fileName(kind: String, extension: String = "csv"): String {
    val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss", Locale.ROOT).format(LocalDateTime.now())
    return "CodeDeck $kind $stamp.$extension"
}
