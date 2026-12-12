package dev.vtoppp.vtop.data

import org.jsoup.Jsoup
import java.util.Locale

data class CalendarDayEvent(
    val date: String, // ISO YYYY-MM-DD
    val dayNumber: Int,
    val monthYear: String,
    val dayOfWeek: String,
    val title: String,
    val subtitle: String = "",
    val eventCategory: String, // "INSTRUCTIONAL", "HOLIDAY", "EXAM", "REMOTE", "NO_CLASS", "INFO"
    val isHoliday: Boolean = false,
    val isInstructional: Boolean = false,
    val isExam: Boolean = false,
)

/** Semester the academic calendar is synced for; its name comes from the local DB. */
const val CALENDAR_SEMESTER_ID = "BL20262701"

object AcademicCalendarParser {
    private val MONTH_MAP = mapOf(
        "JANUARY" to "01", "JAN" to "01",
        "FEBRUARY" to "02", "FEB" to "02",
        "MARCH" to "03", "MAR" to "03",
        "APRIL" to "04", "APR" to "04",
        "MAY" to "05",
        "JUNE" to "06", "JUN" to "06",
        "JULY" to "07", "JUL" to "07",
        "AUGUST" to "08", "AUG" to "08",
        "SEPTEMBER" to "09", "SEP" to "09",
        "OCTOBER" to "10", "OCT" to "10",
        "NOVEMBER" to "11", "NOV" to "11",
        "DECEMBER" to "12", "DEC" to "12",
    )

    private val DAYS_OF_WEEK = listOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday",
    )

    // Word boundaries: "Location" must not read as "CAT", "Meeting" must not read as "TEE"
    private val EXAM_WORDS = Regex(
        "\\b(assessment\\s*test|exam|fat|cat|tee|term\\s*end|mid\\s*semester|end\\s*semester)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val HOLIDAY_WORDS = Regex(
        "\\b(holiday|break|dussehra|jayanti|diwali|pongal|holi)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val MONTH_DATE_REGEX = Regex(
        """processViewCalendar\s*\(\s*(?:&#39;|&apos;|['"])\s*([0-9]{2}-[A-Z]{3}-[0-9]{4})\s*(?:&#39;|&apos;|['"])""",
        RegexOption.IGNORE_CASE,
    )

    private val HEADER_SPLIT_REGEX = Regex("""[\s-]+""")
    private val GENERAL_SUFFIX_REGEX = Regex("""\s*-\s*General\s*$""", RegexOption.IGNORE_CASE)

    /**
     * Extracts available month dates from getDateForSemesterPreview or getListForSemester HTML.
     * Looks for `processViewCalendar('01-OCT-2026')` patterns. VTOP escapes the quotes as
     * `&#39;`, so both forms are accepted.
     */
    fun extractMonthDates(html: String): List<String> =
        MONTH_DATE_REGEX.findAll(html)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()

    /** Extracts selectable classGroupId option values (e.g. COMB, ALL) from preview HTML. */
    fun extractClassGroups(html: String): List<String> {
        val doc = Jsoup.parse(html)
        return doc.select("select#classGroupId option, select[name=classGroupId] option")
            .mapNotNull { opt ->
                val v = opt.attr("value").trim()
                val text = opt.text().trim()
                if (v.isBlank() || text.startsWith("--")) null else v
            }
            .distinct()
    }

    /** Returns the pre-selected classGroupId option if one is marked `selected`. */
    fun extractSelectedClassGroup(html: String): String? {
        val doc = Jsoup.parse(html)
        return doc.selectFirst("select#classGroupId option[selected], select[name=classGroupId] option[selected]")
            ?.attr("value")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * Parses the VTOP calendar matrix HTML for a given month into structured [CalendarDayEvent]s.
     */
    fun parse(html: String, fallbackDate: String = ""): List<CalendarDayEvent> {
        val doc = Jsoup.parse(html)
        val h4Text = doc.selectFirst("table.calendar-table h4, h4")?.text()?.trim() ?: ""

        var monthNum = "10"
        var yearStr = "2026"
        var displayMonthYear = "OCTOBER 2026"

        if (h4Text.isNotBlank()) {
            displayMonthYear = h4Text
            val parts = h4Text.split(HEADER_SPLIT_REGEX).filter { it.isNotBlank() }
            if (parts.isNotEmpty()) {
                val mName = parts[0].uppercase(Locale.US)
                monthNum = MONTH_MAP[mName] ?: "10"
            }
            if (parts.size > 1) {
                yearStr = parts[1].filter { it.isDigit() }.ifBlank { "2026" }
            }
        } else if (fallbackDate.isNotBlank()) {
            val parts = fallbackDate.split("-")
            if (parts.size >= 3) {
                val mName = parts[1].uppercase(Locale.US)
                monthNum = MONTH_MAP[mName] ?: "10"
                yearStr = parts[2].filter { it.isDigit() }.ifBlank { "2026" }
                displayMonthYear = "$mName $yearStr"
            }
        }

        val table = doc.selectFirst("table.calendar-table, table") ?: return emptyList()
        val rows = table.select("tr")
        if (rows.isEmpty()) return emptyList()

        val events = mutableListOf<CalendarDayEvent>()

        for (row in rows) {
            val cells = row.select("td")
            if (cells.isEmpty()) continue

            for (colIdx in cells.indices) {
                val cell = cells[colIdx]
                val spans = cell.select("span").map { it.text().trim() }.filter { it.isNotBlank() }
                if (spans.isEmpty()) continue

                val dayNum = spans[0].toIntOrNull() ?: continue
                val isoDate = String.format(Locale.US, "%s-%s-%02d", yearStr, monthNum, dayNum)
                val dow = if (colIdx < DAYS_OF_WEEK.size) DAYS_OF_WEEK[colIdx] else ""

                val rawNotes = mutableListOf<String>()
                var skipNextParen = false
                for (i in 1 until spans.size) {
                    val trimmed = spans[i].trim()
                    val isParen = trimmed.startsWith("(") && trimmed.endsWith(")")
                    val unwrapped = if (isParen && trimmed.length >= 2) {
                        trimmed.substring(1, trimmed.length - 1).trim()
                    } else {
                        trimmed
                    }
                    if (unwrapped.isBlank()) continue
                    if (isParen && skipNextParen) {
                        skipNextParen = false
                        continue
                    }
                    // Skip irrelevant cohort notes and their immediate parenthetical qualifiers
                    if (unwrapped.contains("Freshers", ignoreCase = true) ||
                        unwrapped.contains("BArch", ignoreCase = true) ||
                        unwrapped.contains("BBA", ignoreCase = true) ||
                        unwrapped.contains("PG_MCA", ignoreCase = true)
                    ) {
                        skipNextParen = true
                        continue
                    }
                    skipNextParen = false
                    val clean = unwrapped.replace(GENERAL_SUFFIX_REGEX, "").trim()
                    if (clean.isNotBlank() && !rawNotes.contains(clean)) {
                        rawNotes.add(clean)
                    }
                }

                val fullText = rawNotes.joinToString(" ").lowercase(Locale.US)
                val isHoliday = HOLIDAY_WORDS.containsMatchIn(fullText)

                val isExam = EXAM_WORDS.containsMatchIn(fullText)

                val isInstructional = fullText.contains("instructional day") && !fullText.contains("no instructional")

                // One precedence, used by the grid too: an exam day matters more than a break
                val category = when {
                    isExam -> "EXAM"
                    isHoliday -> "HOLIDAY"
                    fullText.contains("remote") -> "REMOTE"
                    fullText.contains("no instructional") -> "NO_CLASS"
                    isInstructional -> "INSTRUCTIONAL"
                    else -> if (rawNotes.isEmpty()) "INSTRUCTIONAL" else "INFO"
                }

                val title = when {
                    isExam -> rawNotes.firstOrNull { n -> EXAM_WORDS.containsMatchIn(n) } ?: "Exam"
                    isHoliday -> rawNotes.firstOrNull { n -> HOLIDAY_WORDS.containsMatchIn(n) } ?: "Holiday"
                    isInstructional -> "Instructional Day"
                    fullText.contains("remote") -> "Remote Learning"
                    fullText.contains("no instructional") -> "No Class"
                    else -> rawNotes.firstOrNull() ?: "Instructional Day"
                }

                val subtitle = rawNotes.firstOrNull { it != title }.orEmpty()

                events.add(
                    CalendarDayEvent(
                        date = isoDate,
                        dayNumber = dayNum,
                        monthYear = displayMonthYear,
                        dayOfWeek = dow,
                        title = title,
                        subtitle = subtitle,
                        eventCategory = category,
                        isHoliday = isHoliday,
                        isInstructional = isInstructional,
                        isExam = isExam,
                    ),
                )
            }
        }

        return events.sortedBy { it.date }
    }
}
