package dev.vtoppp.vtop.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class AgendaRow(
    val startIso: String,
    val endIso: String,
    val dayCount: Int,
    val title: String,
    val subtitle: String,
    val category: String,
    val isPast: Boolean,
    val isToday: Boolean,
)

sealed interface UpcomingItem {
    val key: String
    val sortDateIso: String
    val daysUntil: Long

    data class Exam(
        val entry: ExamScheduleEntry,
        val isoDate: String,
        val startTime: LocalTime?,
        val endTime: LocalTime?,
        val isOngoing: Boolean,
        val isNextClosest: Boolean,
        override val daysUntil: Long,
    ) : UpcomingItem {
        override val key: String
            get() = "exam|${entry.semesterSubId}|${entry.examType}|${entry.courseCode}|${entry.slot}|$isoDate|${entry.examTime}"
        override val sortDateIso: String
            get() = isoDate
    }

    data class CalendarEvent(
        val row: AgendaRow,
        val isNextExamFallback: Boolean,
        override val daysUntil: Long,
    ) : UpcomingItem {
        override val key: String
            get() = "cal|${row.startIso}|${row.category}|${row.title}"
        override val sortDateIso: String
            get() = row.startIso
    }
}

object CalendarAgenda {
    fun collapse(events: List<CalendarDayEvent>, todayIso: String): List<AgendaRow> {
        val sorted = events.sortedBy { it.date }
        val rows = mutableListOf<AgendaRow>()
        var runStart: LocalDate? = null
        var runEnd: LocalDate? = null
        var last: CalendarDayEvent? = null

        fun flush() {
            val s = runStart ?: return
            val e = runEnd ?: return
            val l = last ?: return
            val startIso = s.toString()
            val endIso = e.toString()
            rows.add(
                AgendaRow(
                    startIso = startIso,
                    endIso = endIso,
                    dayCount = ChronoUnit.DAYS.between(s, e).toInt() + 1,
                    title = l.title,
                    subtitle = l.subtitle,
                    category = l.eventCategory,
                    isPast = endIso < todayIso,
                    isToday = startIso <= todayIso && todayIso <= endIso,
                )
            )
            runStart = null; runEnd = null; last = null
        }

        for (event in sorted) {
            val d = runCatching { LocalDate.parse(event.date) }.getOrNull() ?: continue
            val p = last
            val canMerge = p != null &&
                p.title == event.title && p.subtitle == event.subtitle &&
                p.eventCategory == event.eventCategory &&
                runEnd?.let { ChronoUnit.DAYS.between(it, d) == 1L } == true
            if (canMerge) {
                runEnd = d
                last = event
            } else {
                flush()
                runStart = d
                runEnd = d
                last = event
            }
        }
        flush()
        return rows
    }

    fun humanCategory(category: String): String = when (category.uppercase()) {
        "HOLIDAY" -> "Holiday"
        "EXAM" -> "Exam"
        "INSTRUCTIONAL" -> "Class"
        "REMOTE" -> "Remote"
        "NO_CLASS" -> "Holiday"
        "INFO" -> "Event"
        else -> category.lowercase().replaceFirstChar { it.uppercase() }
    }

    private val GENERIC_TITLES = setOf("no class", "holiday", "holiday - general", "instructional day")

    private fun isSingleSunday(row: AgendaRow): Boolean =
        row.dayCount == 1 &&
            runCatching { LocalDate.parse(row.startIso).dayOfWeek == DayOfWeek.SUNDAY }.getOrDefault(false)

    /**
     * Resolves a human-meaningful title for an [AgendaRow]: replaces generic VTOP labels
     * ("No Class", "Holiday", etc.) with "Sunday" on single-day Sundays or the day's own
     * description ([AgendaRow.subtitle]) when available.
     */
    fun displayTitle(row: AgendaRow): String {
        val raw = row.title.trim()
        val lower = raw.lowercase()
        val isGeneric = raw.isBlank() || lower in GENERIC_TITLES
        if (lower == "no class" || (row.category.equals("NO_CLASS", ignoreCase = true) && isGeneric)) {
            if (isSingleSunday(row)) return "Sunday"
            return row.subtitle.trim().ifBlank { raw.ifBlank { "No Class" } }
        }
        if (isGeneric) {
            return row.subtitle.trim().ifBlank { raw.ifBlank { "Event" } }
        }
        return raw
    }

    // Now/future special rows: todays continuing run, then upcoming ones
    fun upcoming(events: List<CalendarDayEvent>, todayIso: String, limit: Int = 5): List<AgendaRow> =
        collapse(events, todayIso)
            .filter { row ->
                val c = row.category.uppercase()
                row.endIso >= todayIso &&
                    (c == "HOLIDAY" || c == "EXAM" || c == "REMOTE" || c == "NO_CLASS" || c == "INFO")
            }
            .take(limit)

    // Next special ROW (not day) strictly after today's ongoing run
    fun nextSpecial(events: List<CalendarDayEvent>, todayIso: String): AgendaRow? =
        collapse(events, todayIso).firstOrNull { row ->
            val c = row.category.uppercase()
            row.startIso > todayIso && (c == "HOLIDAY" || c == "EXAM" || c == "REMOTE" || c == "NO_CLASS")
        }

    fun daysBetween(fromIso: String, toIso: String): Long? =
        runCatching { ChronoUnit.DAYS.between(LocalDate.parse(fromIso), LocalDate.parse(toIso)) }.getOrNull()

    /**
     * Combines upcoming [ExamScheduleEntry] items and upcoming calendar [AgendaRow]s into one
     * chronologically ordered carousel list and returns `(items, focusIndex)`, where `focusIndex`
     * points to the next closest exam (or next calendar EXAM run when no schedule is published).
     */
    fun buildUpcomingItems(
        events: List<CalendarDayEvent>,
        exams: List<ExamScheduleEntry>,
        now: LocalDateTime = LocalDateTime.now(),
    ): Pair<List<UpcomingItem>, Int> {
        val today = now.toLocalDate()
        val nowTime = now.toLocalTime()
        val todayIso = today.toString()

        data class RawExam(
            val entry: ExamScheduleEntry,
            val parsedDate: LocalDate?,
            val start: LocalTime?,
            val end: LocalTime?,
            val isOngoing: Boolean,
            val daysUntil: Long,
        )

        val activeExams = exams.mapNotNull { entry ->
            val date = runCatching { LocalDate.parse(entry.examDate) }.getOrNull()
            val (start, end) = ExamScheduleParser.parseTimeRange(entry.examTime, entry.reportingTime)
            if (date != null) {
                if (date.isBefore(today)) return@mapNotNull null
                if (date == today && end != null && !nowTime.isBefore(end)) return@mapNotNull null
                val ongoing = date == today && start != null && !nowTime.isBefore(start) && (end == null || nowTime.isBefore(end))
                RawExam(
                    entry = entry,
                    parsedDate = date,
                    start = start,
                    end = end,
                    isOngoing = ongoing,
                    daysUntil = ChronoUnit.DAYS.between(today, date),
                )
            } else if (entry.examTime.isNotBlank() || entry.venue.isNotBlank() || entry.examSession.isNotBlank()) {
                RawExam(
                    entry = entry,
                    parsedDate = null,
                    start = start,
                    end = end,
                    isOngoing = false,
                    daysUntil = -1L,
                )
            } else {
                null
            }
        }.sortedWith(
            compareBy<RawExam>(
                { it.parsedDate ?: LocalDate.MAX },
                { it.start ?: LocalTime.MAX },
                { it.entry.courseCode },
            ),
        )

        val closestDatedIdx = activeExams.indexOfFirst { it.parsedDate != null }
            .let { if (it >= 0) it else if (activeExams.isNotEmpty()) 0 else -1 }

        val examItems = activeExams.mapIndexed { idx, raw ->
            UpcomingItem.Exam(
                entry = raw.entry,
                isoDate = raw.parsedDate?.toString() ?: "9999-12-31",
                startTime = raw.start,
                endTime = raw.end,
                isOngoing = raw.isOngoing,
                isNextClosest = idx == closestDatedIdx,
                daysUntil = raw.daysUntil,
            )
        }

        val datedExamIsos = examItems.mapNotNull { item ->
            item.isoDate.takeIf { it != "9999-12-31" }
        }
        val calendarRows = upcoming(events, todayIso, limit = 10).filter { row ->
            if (!row.category.equals("EXAM", ignoreCase = true) || datedExamIsos.isEmpty()) {
                true
            } else {
                // Skip generic calendar EXAM bands covered by concrete per-subject exam entries.
                datedExamIsos.none { d -> d in row.startIso..row.endIso }
            }
        }
        val firstFallbackExamRowKey = if (examItems.isEmpty()) {
            calendarRows.firstOrNull { it.category.equals("EXAM", ignoreCase = true) }?.startIso
        } else null

        val calItems = calendarRows.map { row ->
            val days = (daysBetween(todayIso, row.startIso) ?: 0L).coerceAtLeast(0L)
            UpcomingItem.CalendarEvent(
                row = row,
                isNextExamFallback = firstFallbackExamRowKey != null &&
                    row.category.equals("EXAM", ignoreCase = true) &&
                    row.startIso == firstFallbackExamRowKey,
                daysUntil = days,
            )
        }

        val combined = (examItems + calItems).sortedWith(
            compareBy<UpcomingItem>(
                { it.sortDateIso },
                { if (it is UpcomingItem.Exam) 0 else 1 },
                { (it as? UpcomingItem.Exam)?.startTime ?: LocalTime.MAX },
                { it.key },
            ),
        )

        val focusIdx = combined.indexOfFirst {
            (it is UpcomingItem.Exam && it.isNextClosest) ||
                (it is UpcomingItem.CalendarEvent && it.isNextExamFallback)
        }.coerceAtLeast(0)

        return combined to focusIdx
    }
}