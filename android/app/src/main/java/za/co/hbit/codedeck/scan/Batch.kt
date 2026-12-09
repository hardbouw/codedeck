package za.co.hbit.codedeck.scan

import za.co.hbit.codedeck.parse.CodeFormat

/** One row of a batch. [time] is when the row's value was first scanned. */
data class BatchRow(val id: Long, val format: CodeFormat, val value: String, val count: Int, val time: Long)

object Batch {
    /**
     * With [dedupe] there is one row per format and value, with a count; without it, one row per
     * accepted scan.
     */
    fun add(rows: List<BatchRow>, format: CodeFormat, value: String, now: Long, dedupe: Boolean): List<BatchRow> {
        if (dedupe) {
            val index = rows.indexOfFirst { it.format == format && it.value == value }
            if (index >= 0) return rows.toMutableList().also { it[index] = it[index].copy(count = it[index].count + 1) }
        }
        val id = (rows.maxOfOrNull { it.id } ?: 0L) + 1
        return rows + BatchRow(id, format, value, 1, now)
    }

    fun total(rows: List<BatchRow>): Int = rows.sumOf { it.count }
}
