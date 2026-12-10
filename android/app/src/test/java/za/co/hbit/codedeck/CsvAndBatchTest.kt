package za.co.hbit.codedeck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import za.co.hbit.codedeck.export.Csv
import za.co.hbit.codedeck.export.CsvRow
import za.co.hbit.codedeck.export.Dates
import za.co.hbit.codedeck.history.isRepeat
import za.co.hbit.codedeck.parse.CodeFormat
import za.co.hbit.codedeck.scan.Batch
import za.co.hbit.codedeck.scan.BatchRow
import za.co.hbit.codedeck.scan.ScanGate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class CsvAndBatchTest {
    private val zone = ZoneId.of("Africa/Johannesburg")
    private val time = LocalDateTime.of(2026, 12, 9, 21, 5, 7).atZone(zone).toInstant().toEpochMilli()

    @Test fun bomHeaderAndCrlf() {
        val csv = Csv.build(listOf(CsvRow(time, CodeFormat.EAN_13, "6001234567899")), withCount = false, zone = zone)
        assertEquals(
            "﻿date,time,format,type,value\r\n09 Dec 2026,21:05:07,EAN-13,product,6001234567899\r\n",
            csv,
        )
        assertEquals(listOf(0xEF, 0xBB, 0xBF), csv.toByteArray().take(3).map { it.toInt() and 0xFF })
    }

    @Test fun quoting() {
        assertEquals("plain", Csv.field("plain"))
        assertEquals("\"a,b\"", Csv.field("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", Csv.field("say \"hi\""))
        assertEquals("\"two\r\nlines\"", Csv.field("two\r\nlines"))
    }

    @Test fun formulasAreDefused() {
        for (value in listOf("=1+1", "+27821234567", "-5", "@SUM(A1)", "\tx")) assertEquals("'$value", Csv.guard(value))
        assertEquals("a=b", Csv.guard("a=b"))
        val csv = Csv.build(listOf(CsvRow(time, CodeFormat.QR, "=HYPERLINK(\"x\")")), withCount = false, zone = zone)
        assertTrue(csv, csv.contains(",\"'=HYPERLINK(\"\"x\"\")\"\r\n"))
    }

    @Test fun batchCounts() {
        val csv = Csv.build(listOf(CsvRow(time, CodeFormat.CODE_128, "A1", 3)), withCount = true, zone = zone)
        assertEquals("﻿date,time,format,type,value,count\r\n09 Dec 2026,21:05:07,Code 128,text,A1,3\r\n", csv)
    }

    @Test fun datesStayEnZaWhateverTheDefaultLocale() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("fr-FR"))
            assertEquals("09 Dec 2026", Dates.date(time, zone))
            assertEquals("21:05", Dates.time(time, zone))
            assertEquals("09 Dec 2026 21:05", Dates.dateTime(time, zone))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun batchDedupes() {
        var rows = emptyList<BatchRow>()
        rows = Batch.add(rows, CodeFormat.EAN_13, "1", 10, dedupe = true)
        rows = Batch.add(rows, CodeFormat.EAN_13, "2", 20, dedupe = true)
        rows = Batch.add(rows, CodeFormat.EAN_13, "1", 30, dedupe = true)
        rows = Batch.add(rows, CodeFormat.CODE_128, "1", 40, dedupe = true)
        assertEquals(listOf(2, 1, 1), rows.map { it.count })
        assertEquals(4, Batch.total(rows))
        assertEquals("a row keeps the time it was first scanned", 10L, rows[0].time)
        assertEquals(3, rows.map { it.id }.distinct().size)
    }

    @Test fun batchWithoutDedupeKeepsEveryScan() {
        var rows = emptyList<BatchRow>()
        repeat(3) { rows = Batch.add(rows, CodeFormat.QR, "same", it.toLong(), dedupe = false) }
        assertEquals(listOf(1, 1, 1), rows.map { it.count })
        assertEquals(listOf(1L, 2L, 3L), rows.map { it.id })
    }

    @Test fun gateIgnoresACodeThatStaysInView() {
        val gate = ScanGate(repeatAfterMs = 1500, goneAfterMs = 500)
        assertEquals(listOf("a"), gate.frame(listOf("a"), 0))
        for (t in 100L..1400L step 100) assertEquals(emptyList<String>(), gate.frame(listOf("a"), t))
        assertEquals("accepted again after 1.5 s", listOf("a"), gate.frame(listOf("a"), 1500))
    }

    @Test fun gateAcceptsACodeThatLeftAndCameBack() {
        val gate = ScanGate(repeatAfterMs = 1500, goneAfterMs = 500)
        gate.frame(listOf("a"), 0)
        assertEquals("one missed frame is not leaving", emptyList<String>(), gate.frame(emptyList(), 100))
        assertEquals(emptyList<String>(), gate.frame(listOf("a"), 200))
        gate.frame(emptyList(), 600)
        assertEquals(listOf("a"), gate.frame(listOf("a"), 800))
    }

    @Test fun gateHandlesSeveralCodesAtOnce() {
        val gate = ScanGate()
        assertEquals(listOf("a", "b"), gate.frame(listOf("a", "b", "a"), 0))
        assertEquals(listOf("c"), gate.frame(listOf("a", "b", "c"), 100))
    }

    @Test fun holdStopsACodeFromRetriggeringOnResume() {
        val gate = ScanGate(repeatAfterMs = 1500, goneAfterMs = 500)
        gate.frame(listOf("a"), 0)
        gate.hold(listOf("a"), 10_000)
        assertEquals(emptyList<String>(), gate.frame(listOf("a"), 10_100))
    }

    @Test fun slowFramesDoNotCountAsLeaving() {
        val gate = ScanGate(repeatAfterMs = 1500, goneAfterMs = 500)
        gate.frame(listOf("a"), 0)
        assertEquals(emptyList<String>(), gate.frame(listOf("a"), 900))
    }

    @Test fun heldUntilGone() {
        val gate = ScanGate(repeatAfterMs = 1500, goneAfterMs = 500)
        gate.hold(listOf("a"), 0, untilGone = true)
        for (t in 100L..5000L step 100) assertEquals(emptyList<String>(), gate.frame(listOf("a"), t))
        gate.frame(emptyList(), 5100)
        gate.frame(emptyList(), 5700)
        assertEquals(listOf("a"), gate.frame(listOf("a"), 5800))
    }

    @Test fun rescanOfTheNewestWithinFiveSecondsIsARepeat() {
        assertTrue(isRepeat("QR", "x", 1000, "QR", "x", 5999))
        assertFalse(isRepeat("QR", "x", 1000, "QR", "x", 6000))
        assertFalse(isRepeat("QR", "x", 1000, "QR", "y", 1100))
        assertFalse(isRepeat("QR", "x", 1000, "CODE_128", "x", 1100))
        assertFalse(isRepeat(null, null, 0, "QR", "x", 1100))
    }

    @Test fun everyMonthHasThreeLetters() {
        val zone = java.time.ZoneId.of("Africa/Johannesburg")
        val months = (1..12).map { m ->
            val millis = java.time.ZonedDateTime.of(2026, m, 9, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
            Dates.date(millis, zone)
        }
        assertEquals("09 Sep 2026", months[8])
        assertEquals(listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"), months.map { it.substring(3, 6) })
    }
}
