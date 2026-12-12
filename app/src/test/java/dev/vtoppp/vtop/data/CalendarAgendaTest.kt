package dev.vtoppp.vtop.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarAgendaTest {

    private fun day(iso: String, title: String, category: String, subtitle: String = ""): CalendarDayEvent =
        CalendarDayEvent(
            date = iso,
            dayNumber = iso.takeLast(2).toInt(),
            monthYear = "OCTOBER 2026",
            dayOfWeek = "",
            title = title,
            subtitle = subtitle,
            eventCategory = category,
            isHoliday = category == "HOLIDAY",
            isInstructional = category == "INSTRUCTIONAL",
            isExam = category == "EXAM",
        )

    @Test
    fun collapse_mergesConsecutiveIdenticalDays() {
        val events = (2..7).map { day("2026-10-%02d".format(it), "Diwali Break", "HOLIDAY", "No Instructional Day - General") }
        val rows = CalendarAgenda.collapse(events, "2026-10-01")
        assertEquals(1, rows.size)
        assertEquals("2026-10-02", rows[0].startIso)
        assertEquals("2026-10-07", rows[0].endIso)
        assertEquals(6, rows[0].dayCount)
        assertTrue(rows[0].isPast.not())
    }

    @Test
    fun collapse_doesNotMergeAcrossDifferentTitlesOrDates() {
        val events = listOf(
            day("2026-10-01", "Gandhi Jayanti", "HOLIDAY"),
            day("2026-10-02", "Diwali Break", "HOLIDAY"),
            day("2026-10-04", "Diwali Break", "HOLIDAY"),
        )
        val rows = CalendarAgenda.collapse(events, "2026-10-01")
        assertEquals(3, rows.size)
        assertEquals(1, rows[2].dayCount)
        assertTrue(rows[2].dayCount == 1)
    }

    @Test
    fun collapse_marksTodayAndPast() {
        val events = listOf(day("2026-10-31", "Semester break for students only", "HOLIDAY"))
        val today = CalendarAgenda.collapse(events, "2026-10-31").single()
        assertTrue(today.isToday)
        assertFalse(today.isPast)
        val past = CalendarAgenda.collapse(events, "2026-11-02").single()
        assertTrue(past.isPast)
    }

    @Test
    fun nextSpecial_skipsInstructionalAndPast() {
        val events = listOf(
            day("2026-10-01", "Instructional Day", "INSTRUCTIONAL"),
            day("2026-10-02", "Gandhi Jayanti", "HOLIDAY"),
            day("2026-10-05", "CAT-1", "EXAM"),
        )
        val next = CalendarAgenda.nextSpecial(events, "2026-09-30")
        assertEquals("2026-10-02", next?.startIso)
        val none = CalendarAgenda.nextSpecial(events, "2026-10-05")
        assertEquals(null, none)
    }

    @Test
    fun upcoming_returnsOngoingAndFutureSpecialsOnly() {
        val events = listOf(
            day("2026-11-01", "Instructional Day", "INSTRUCTIONAL"),
            day("2026-11-07", "Diwali Break", "HOLIDAY"),
            day("2026-11-08", "Diwali Break", "HOLIDAY"),
            day("2026-11-10", "Convergence", "INFO"),
            day("2026-11-12", "Instructional Day", "INSTRUCTIONAL"),
        )
        val u = CalendarAgenda.upcoming(events, "2026-11-08")
        assertEquals(2, u.size)
        assertEquals("2026-11-07", u[0].startIso)
        assertEquals("2026-11-10", u[1].startIso)
    }

    @Test
    fun humanCategory_coversKnownCategories() {
        assertEquals("Holiday", CalendarAgenda.humanCategory("HOLIDAY"))
        assertEquals("Exam", CalendarAgenda.humanCategory("EXAM"))
        assertEquals("Class", CalendarAgenda.humanCategory("INSTRUCTIONAL"))
        assertEquals("Holiday", CalendarAgenda.humanCategory("NO_CLASS"))
    }

    @Test
    fun buildUpcomingItems_focusesNextClosestExamAndDeduplicatesOverlap() {
        val events = listOf(
            day("2026-12-14", "Winter Convocation", "HOLIDAY"),
            day("2026-12-18", "Mid Term Examination", "EXAM"),
            day("2026-12-19", "Mid Term Examination", "EXAM"),
        )
        val exams = listOf(
            // Earlier today, already finished by 13:00
            ExamScheduleEntry(
                regNo = "24BCY10147",
                semesterSubId = "BL20262705",
                examType = "MT",
                courseCode = "DONE101",
                courseTitle = "Finished Paper",
                examDate = "2026-12-13",
                examTime = "09:00 AM - 11:00 AM",
                venue = "AB-101",
            ),
            // Next closest upcoming exam (even though a Holiday occurs before Dec 18!)
            ExamScheduleEntry(
                regNo = "24BCY10147",
                semesterSubId = "BL20262705",
                examType = "MT",
                courseCode = "CSE3006",
                courseTitle = "Computer Networks",
                examDate = "2026-12-18",
                examTime = "10:00 AM - 11:30 AM",
                venue = "AB02-320",
                seatNo = "14",
            ),
            ExamScheduleEntry(
                regNo = "24BCY10147",
                semesterSubId = "BL20262705",
                examType = "MT",
                courseCode = "MAT2003",
                courseTitle = "Linear Algebra",
                examDate = "2026-12-20",
                examTime = "10:00 AM - 11:30 AM",
                venue = "",
            ),
        )

        val now = java.time.LocalDateTime.of(2026, 12, 13, 13, 0)
        val (items, focusIdx) = CalendarAgenda.buildUpcomingItems(events, exams, now)

        // Finished exam excluded; overlapping generic calendar EXAM band deduplicated; Holiday + 2 exams remain
        assertEquals(3, items.size)
        assertTrue(items[0] is UpcomingItem.CalendarEvent)
        assertEquals("Winter Convocation", (items[0] as UpcomingItem.CalendarEvent).row.title)

        // Focus index lands directly on CSE3006 (index 1)
        assertEquals(1, focusIdx)
        val closest = items[focusIdx] as UpcomingItem.Exam
        assertEquals("CSE3006", closest.entry.courseCode)
        assertEquals("AB02-320", closest.entry.venue)
        assertTrue(closest.isNextClosest)

        val later = items[2] as UpcomingItem.Exam
        assertEquals("", later.entry.venue)
        assertFalse(later.isNextClosest)
    }

    @Test
    fun buildUpcomingItems_fallsBackToCalendarExamWhenNoScheduleExists() {
        val events = listOf(
            day("2026-12-14", "Republic Holiday", "HOLIDAY"),
            day("2026-12-18", "Mid Term Examination", "EXAM"),
        )
        val now = java.time.LocalDateTime.of(2026, 12, 13, 9, 0)
        val (items, focusIdx) = CalendarAgenda.buildUpcomingItems(events, emptyList(), now)

        assertEquals(2, items.size)
        assertEquals(1, focusIdx)
        val fallbackExam = items[focusIdx] as UpcomingItem.CalendarEvent
        assertTrue(fallbackExam.isNextExamFallback)
        assertEquals("EXAM", fallbackExam.row.category)
    }

    @Test
    fun upcomingFormattingHelpers_stayCompactAndConsistent() {
        assertEquals("~in 2 days", dev.vtoppp.vtop.ui.home.compactCountdownLabel(2))
        assertEquals("Tomorrow", dev.vtoppp.vtop.ui.home.compactCountdownLabel(1))
        assertEquals("Today", dev.vtoppp.vtop.ui.home.compactCountdownLabel(0))
        assertEquals("10:00–11:30 AM", dev.vtoppp.vtop.ui.home.formatCompactExamRange("10:00 AM - 11:30 AM"))
        assertEquals("11:30 AM–01:00 PM", dev.vtoppp.vtop.ui.home.formatCompactExamRange("11:30 AM - 01:00 PM"))
    }

    @Test
    fun displayTitle_usesSundayOnSundaysAndDescriptionOtherwise() {
        val events = listOf(
            day("2026-12-13", "No Class", "NO_CLASS", "No Instructional Day"), // Sunday
            day("2026-12-25", "Holiday", "HOLIDAY", "Christmas"),
            day("2026-12-26", "No Class", "NO_CLASS", "No Instructional Day"), // Saturday
            day("2026-12-27", "No Class", "NO_CLASS", "No Instructional Day"), // Sunday (collapsed weekend)
            day("2027-04-02", "Good Friday (Sectional Holiday)", "HOLIDAY", "No Instructional Day"),
        )
        val rows = CalendarAgenda.collapse(events, "2026-12-13")
        assertEquals(4, rows.size)
        assertEquals("Sunday", CalendarAgenda.displayTitle(rows[0]))
        assertEquals("Christmas", CalendarAgenda.displayTitle(rows[1]))
        assertEquals("No Instructional Day", CalendarAgenda.displayTitle(rows[2]))
        assertEquals("Good Friday (Sectional Holiday)", CalendarAgenda.displayTitle(rows[3]))
    }
}
