package dev.vtoppp.vtop.data

import org.jsoup.Jsoup
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

object ExamScheduleParser {

    private val PLACEHOLDERS = setOf(
        "", "-", "--", "---", "n/a", "na", "nil", "tbd", "tba",
        "not allotted", "not allocated", "not available", "to be announced", "null",
    )

    private val DATE_FORMATTERS = listOf(
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d-MMM-yyyy").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MMM-yyyy").toFormatter(Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM yyyy").toFormatter(Locale.ENGLISH),
    )

    private val TIME_SPLIT_REGEX = Regex("""\s*(?:-|–|—|\bto\b)\s*""", RegexOption.IGNORE_CASE)

    /** True when the HTML looks like a real VTOP Exam Schedule response (even if empty). */
    fun isValidResponse(html: String): Boolean {
        if (html.isBlank()) return false
        val lower = html.lowercase(Locale.US)
        return lower.contains("examschedule") ||
            lower.contains("course code") ||
            lower.contains("no record") ||
            lower.contains("customtable") ||
            lower.contains("semestersubid")
    }

    /** Cleans placeholder strings ("-", "Not Allotted", etc.) to empty string. */
    fun cleanField(raw: String): String {
        val trimmed = raw.trim().replace(Regex("""\s+"""), " ")
        return if (trimmed.lowercase(Locale.US) in PLACEHOLDERS) "" else trimmed
    }

    /** Normalizes VTOP exam dates like `18-Dec-2026` to ISO `yyyy-MM-dd` when possible. */
    fun normalizeDate(raw: String): String {
        val clean = cleanField(raw)
        if (clean.isEmpty()) return ""
        for (fmt in DATE_FORMATTERS) {
            runCatching { LocalDate.parse(clean, fmt) }.getOrNull()?.let { return it.toString() }
        }
        return clean
    }

    /** Parses `"10:00 AM - 11:30 AM"` or `"14:00 PM - 15:30 PM"` into start/end [LocalTime]s. */
    fun parseTimeRange(examTime: String, reportingTime: String = ""): Pair<LocalTime?, LocalTime?> {
        val clean = cleanField(examTime)
        if (clean.isNotEmpty()) {
            val parts = clean.split(TIME_SPLIT_REGEX).filter { it.isNotBlank() }
            if (parts.size >= 2) {
                return UserDatabase.parseTime(parts[0]) to UserDatabase.parseTime(parts[1])
            }
            UserDatabase.parseTime(clean)?.let { return it to null }
        }
        val rep = cleanField(reportingTime)
        return if (rep.isNotEmpty()) UserDatabase.parseTime(rep) to null else null to null
    }

    /**
     * Parses `examinations/doSearchExamScheduleForStudent` HTML tables.
     * Supports header-driven mapping as well as positional 12- and 13-column layouts.
     */
    fun parse(html: String, regNo: String, semesterSubId: String = ""): List<ExamScheduleEntry> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html)
        val table = doc.selectFirst("table.customTable")
            ?: doc.select("table").firstOrNull { t ->
                val text = t.text()
                text.contains("Course Code", ignoreCase = true) || text.contains("Exam Date", ignoreCase = true)
            }
            ?: return emptyList()

        val entries = mutableListOf<ExamScheduleEntry>()
        var currentExamType = ""
        var cols: ColumnMap? = null

        for (row in table.select("tr")) {
            val cellElements = row.select("th, td")
            if (cellElements.isEmpty()) continue
            val values = cellElements.map { it.text().trim() }

            // Single spanned group header row (e.g. "CAT1", "MT", "FAT")
            if (values.size == 1) {
                val label = cleanField(values[0])
                if (label.isNotEmpty() && !label.contains("no record", ignoreCase = true)) {
                    currentExamType = label
                }
                continue
            }

            // Detect header row
            val isHeader = cellElements.all { it.normalName() == "th" } ||
                values.any { it.equals("Course Code", ignoreCase = true) } ||
                values.firstOrNull()?.startsWith("S.No", ignoreCase = true) == true ||
                values.firstOrNull()?.startsWith("Sl.No", ignoreCase = true) == true
            if (isHeader) {
                cols = ColumnMap.fromHeaders(values)
                continue
            }

            if (values.size < 8) continue

            val map = cols ?: ColumnMap.positional(values.size)
            val code = values.getOrNull(map.code)?.trim().orEmpty()
            if (code.isBlank() || code.contains("no record", ignoreCase = true)) continue

            val title = values.getOrNull(map.title)?.trim().orEmpty()
            val slot = cleanField(values.getOrNull(map.slot).orEmpty())
            val examDate = normalizeDate(values.getOrNull(map.date).orEmpty())
            val examSession = cleanField(values.getOrNull(map.session).orEmpty())
            val reportingTime = if (map.reporting >= 0) cleanField(values.getOrNull(map.reporting).orEmpty()) else ""
            val examTime = cleanField(values.getOrNull(map.examTime).orEmpty())
            val venue = cleanField(values.getOrNull(map.venue).orEmpty())
            val seatLocation = if (map.seatLocation >= 0) cleanField(values.getOrNull(map.seatLocation).orEmpty()) else ""
            val seatNo = if (map.seatNo >= 0) cleanField(values.getOrNull(map.seatNo).orEmpty()) else ""

            entries.add(
                ExamScheduleEntry(
                    regNo = regNo,
                    semesterSubId = semesterSubId,
                    examType = currentExamType,
                    courseCode = code,
                    courseTitle = title,
                    slot = slot,
                    examDate = examDate,
                    examSession = examSession,
                    reportingTime = reportingTime,
                    examTime = examTime,
                    venue = venue,
                    seatLocation = seatLocation,
                    seatNo = seatNo,
                ),
            )
        }

        return entries
    }

    private data class ColumnMap(
        val code: Int,
        val title: Int,
        val slot: Int,
        val date: Int,
        val session: Int,
        val reporting: Int,
        val examTime: Int,
        val venue: Int,
        val seatLocation: Int,
        val seatNo: Int,
    ) {
        companion object {
            fun fromHeaders(headers: List<String>): ColumnMap {
                val lower = headers.map { it.lowercase(Locale.US) }
                val fallback = positional(headers.size)
                fun idx(defaultIdx: Int, predicate: (String) -> Boolean): Int =
                    lower.indexOfFirst(predicate).let { if (it >= 0) it else defaultIdx }

                return ColumnMap(
                    code = idx(fallback.code) { it.contains("course code") || it == "code" },
                    title = idx(fallback.title) { it.contains("course title") || it.contains("course name") || it == "title" },
                    slot = idx(fallback.slot) { it.contains("slot") },
                    date = idx(fallback.date) { it.contains("exam date") || it == "date" },
                    session = idx(fallback.session) { it.contains("session") },
                    reporting = lower.indexOfFirst { it.contains("reporting") },
                    examTime = idx(fallback.examTime) { it.contains("exam time") || (it.contains("time") && !it.contains("reporting")) },
                    venue = idx(fallback.venue) { it.contains("venue") || it.contains("room") },
                    seatLocation = lower.indexOfFirst { it.contains("seat location") || it == "location" },
                    seatNo = lower.indexOfFirst { it.contains("seat no") || (it.contains("seat") && !it.contains("location")) },
                )
            }

            fun positional(size: Int): ColumnMap = if (size >= 13) {
                ColumnMap(
                    code = 1,
                    title = 2,
                    slot = 5,
                    date = 6,
                    session = 7,
                    reporting = 8,
                    examTime = 9,
                    venue = 10,
                    seatLocation = 11,
                    seatNo = 12,
                )
            } else {
                ColumnMap(
                    code = 1,
                    title = 2,
                    slot = 5,
                    date = 6,
                    session = 7,
                    reporting = -1,
                    examTime = 8,
                    venue = 9,
                    seatLocation = if (size > 10) 10 else -1,
                    seatNo = if (size > 11) 11 else -1,
                )
            }
        }
    }
}
