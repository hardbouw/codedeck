package za.co.hbit.codedeck.export

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** South African date and time formats, whatever language the app is shown in. */
object Dates {
    private val locale = Locale.forLanguageTag("en-ZA")
    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val time = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val seconds = DateTimeFormatter.ofPattern("HH:mm:ss", locale)

    private fun at(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone)

    /** dd MMM yyyy. Months are spelled out here: en-ZA writes September as "Sept". */
    fun date(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val day = at(millis, zone)
        return "%02d %s %d".format(Locale.ROOT, day.dayOfMonth, months[day.monthValue - 1], day.year)
    }
    fun time(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String = time.format(at(millis, zone))
    fun timeWithSeconds(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String = seconds.format(at(millis, zone))
    fun dateTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String = "${date(millis, zone)} ${time(millis, zone)}"
}
