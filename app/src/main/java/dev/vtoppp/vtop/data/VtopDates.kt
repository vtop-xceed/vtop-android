package dev.vtoppp.vtop.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/** One home for VTOP date/time spellings: "08:30", "8:30 AM", "18-Dec-2026", "18-12-2026". */
object VtopDates {

    private val DATE_FORMATTERS = listOf(
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d-MMM-yyyy").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MMM-yyyy").toFormatter(Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM yyyy").toFormatter(Locale.ENGLISH),
    )

    /** Normalizes a VTOP date spelling to ISO `yyyy-MM-dd`, or null when no known format matches. */
    fun parseVtopDate(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        for (fmt in DATE_FORMATTERS) {
            runCatching { LocalDate.parse(clean, fmt) }.getOrNull()?.let { return it.toString() }
        }
        return null
    }

    fun monthNumber(name: String): Int? = MONTH_NUMBERS[name.trim().uppercase(Locale.US)]

    private val MONTH_NUMBERS = mapOf(
        "JANUARY" to 1, "JAN" to 1,
        "FEBRUARY" to 2, "FEB" to 2,
        "MARCH" to 3, "MAR" to 3,
        "APRIL" to 4, "APR" to 4,
        "MAY" to 5,
        "JUNE" to 6, "JUN" to 6,
        "JULY" to 7, "JUL" to 7,
        "AUGUST" to 8, "AUG" to 8,
        "SEPTEMBER" to 9, "SEP" to 9,
        "OCTOBER" to 10, "OCT" to 10,
        "NOVEMBER" to 11, "NOV" to 11,
        "DECEMBER" to 12, "DEC" to 12,
    )

    /** "AUGUST 2026" or "AUG 2026" -> the first day of that month. */
    fun parseMonthKey(monthKey: String): LocalDate? {
        val parts = monthKey.trim().split(Regex("""\s+"""))
        val month = parts.firstOrNull()?.let { monthNumber(it) }
        val year = parts.getOrNull(1)?.toIntOrNull()
        return if (month != null && year != null) LocalDate.of(year, month, 1) else null
    }

    /** Parses "08:30", "8:30 AM", "14:00 PM" style times. Moved verbatim from UserDatabase. */
    fun parseTime(str: String): LocalTime? {
        var s = 0
        var e = str.length
        while (s < e && str[s].isWhitespace()) s++
        while (e > s && str[e - 1].isWhitespace()) e--
        if (s >= e) return null

        var spaceIdx = -1
        for (i in s until e) {
            if (str[i] == ' ') {
                spaceIdx = i
                break
            }
        }
        val timeEnd = if (spaceIdx >= 0) spaceIdx else e

        var colonIdx = -1
        for (i in s until timeEnd) {
            if (str[i] == ':') {
                colonIdx = i
                break
            }
        }

        var hour = parseDigits(str, s, if (colonIdx >= 0) colonIdx else timeEnd) ?: return null
        val minute = if (colonIdx >= 0) {
            parseDigits(str, colonIdx + 1, timeEnd) ?: return null
        } else {
            0
        }

        if (spaceIdx >= 0) {
            val amPmStart = spaceIdx + 1
            var amPmEnd = amPmStart
            while (amPmEnd < e && str[amPmEnd] != ' ') amPmEnd++
            if (amPmEnd - amPmStart == 2) {
                val c0 = str[amPmStart]
                val c1 = str[amPmStart + 1]
                if (c1 == 'M' || c1 == 'm') {
                    if ((c0 == 'P' || c0 == 'p') && hour < 12) hour += 12
                    else if ((c0 == 'A' || c0 == 'a') && hour == 12) hour = 0
                }
            }
        }

        return LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    /**
     * Minutes since midnight for sorting timetable columns; [Int.MAX_VALUE] when unparseable.
     * ponytail: hour-only strings ("8") now parse as 08:00 instead of sorting last; VTOP times always carry minutes.
     */
    fun parseTimeToMinutes(str: String): Int =
        parseTime(str)?.let { it.hour * 60 + it.minute } ?: Int.MAX_VALUE

    private fun parseDigits(str: String, start: Int, end: Int): Int? {
        if (start >= end) return null
        var value = 0
        for (i in start until end) {
            val d = str[i] - '0'
            if (d !in 0..9) return null
            if (value < 1000) value = value * 10 + d
        }
        return value
    }
}

/** ISO `yyyy-MM-dd` parse that returns null instead of throwing. */
fun String.toLocalDateOrNull(): LocalDate? =
    runCatching { LocalDate.parse(this) }.getOrNull()
