package za.co.hbit.codedeck.export

import za.co.hbit.codedeck.parse.CodeFormat
import za.co.hbit.codedeck.parse.parseContent
import java.time.ZoneId

/** One line of an export. [count] is only used for batches. */
data class CsvRow(val time: Long, val format: CodeFormat, val value: String, val count: Int = 1)

/** RFC 4180 CSV with a UTF-8 byte order mark and CRLF line ends, which Excel opens correctly. */
object Csv {
    private const val BOM = "\uFEFF"

    /** Stops a spreadsheet from running a scanned value as a formula. */
    fun guard(value: String): String = if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value

    fun field(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\r' || it == '\n' }) "\"" + value.replace("\"", "\"\"") + "\""
        else value

    fun build(rows: List<CsvRow>, withCount: Boolean, zone: ZoneId = ZoneId.systemDefault()): String {
        val header = mutableListOf("date", "time", "format", "type", "value")
        if (withCount) header += "count"
        val lines = mutableListOf(header)
        for (row in rows) {
            val line = mutableListOf(
                Dates.date(row.time, zone),
                Dates.timeWithSeconds(row.time, zone),
                row.format.label,
                parseContent(row.value, row.format).type.csv,
                guard(row.value),
            )
            if (withCount) line += row.count.toString()
            lines += line
        }
        return BOM + lines.joinToString("") { line -> line.joinToString(",", transform = ::field) + "\r\n" }
    }
}
