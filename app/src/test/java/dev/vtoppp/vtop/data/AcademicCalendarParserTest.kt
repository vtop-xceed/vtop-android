package dev.vtoppp.vtop.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicCalendarParserTest {

    // ponytail: fixtures live on the test classpath so CI runs these instead of silently skipping
    private fun fixture(name: String): String =
        requireNotNull(javaClass.getResourceAsStream("/fixtures/$name")) { "missing fixture $name" }
            .bufferedReader().use { it.readText() }

    @Test
    fun extractMonthDatesFromPreviewHtml() {
        val html = fixture("getDateForSemesterPreview.html")
        val months = AcademicCalendarParser.extractMonthDates(html)
        assertTrue("Months extracted", months.isNotEmpty())
        assertTrue("Contains OCT-2026", months.contains("01-OCT-2026"))
        assertTrue("Contains JUN-2026", months.contains("01-JUN-2026"))
        assertEquals(6, months.size)
    }

    @Test
    fun parseOctober2026Calendar() {
        val html = fixture("processViewCalendar_OCT2026.html")
        val events = AcademicCalendarParser.parse(html)
        assertEquals("31 days in October", 31, events.size)

        val oct2 = events.firstOrNull { it.date == "2026-10-02" }
        assertTrue("Oct 2 found", oct2 != null)
        assertTrue("Oct 2 is holiday", oct2!!.isHoliday)
        assertTrue("Oct 2 mentions Gandhi Jayanti", oct2.title.contains("Gandhi") || oct2.subtitle.contains("Gandhi") || oct2.title.contains("Holiday"))

        val oct20 = events.firstOrNull { it.date == "2026-10-20" }
        assertTrue("Oct 20 found", oct20 != null)
        assertTrue("Oct 20 is holiday", oct20!!.isHoliday)
        assertTrue("Oct 20 mentions Dussehra", oct20.title.contains("Dussehra") || oct20.subtitle.contains("Dussehra"))

        val oct29 = events.firstOrNull { it.date == "2026-10-29" }
        assertTrue("Oct 29 found", oct29 != null)
        assertTrue("Oct 29 is exam", oct29!!.isExam)
        assertEquals("Thursday", oct29.dayOfWeek)

        val oct31 = events.firstOrNull { it.date == "2026-10-31" }
        assertTrue("Oct 31 found", oct31 != null)
        // Oct 31 mixes Final Assessment Tests with a Freshers-cohort "(Semester break...)"
        // parenthetical the parser intentionally skips, so it reads as an exam day.
        assertTrue("Oct 31 is exam day", oct31!!.isExam)
        assertTrue("Oct 31 title is the assessment test", oct31.title.contains("Final Assessment Test"))
    }

    @Test
    fun extractsClassGroupsAndSkipsCohortParentheticalExamNotes() {
        val previewHtml = """
            <select name="classGroupId" id="classGroupId">
                <option value="COMB" selected="selected">All Class Group</option>
                <option value="ALL">General</option>
            </select>
        """.trimIndent()
        assertEquals("COMB", AcademicCalendarParser.extractSelectedClassGroup(previewHtml))
        assertEquals(listOf("COMB", "ALL"), AcademicCalendarParser.extractClassGroups(previewHtml))

        val monthHtml = """
            <table class="calendar-table">
                <h4>DECEMBER-2026</h4>
                <tr><th>Sunday</th><th>Monday</th><th>Tuesday</th><th>Wednesday</th><th>Thursday</th><th>Friday</th><th>Saturday</th></tr>
                <tr>
                    <td></td><td></td>
                    <td>
                        <span>1</span>
                        <span>Instructional Day - General</span>
                        <span>CAT - II - Freshers</span>
                        <span>(Continuous Assessment Test-2)</span>
                    </td>
                    <td>
                        <span>2</span>
                        <span>CAT - I - General</span>
                        <span>(Continuous Assessment Test-1 (CAT-1))</span>
                    </td>
                </tr>
            </table>
        """.trimIndent()
        val parsed = AcademicCalendarParser.parse(monthHtml)
        assertEquals(2, parsed.size)
        val dec1 = parsed[0]
        assertEquals("2026-12-01", dec1.date)
        assertFalse("Freshers exam note must not mark General day as exam", dec1.isExam)
        assertEquals("INSTRUCTIONAL", dec1.eventCategory)

        val dec2 = parsed[1]
        assertEquals("CAT - I", dec2.title)
        assertEquals("Continuous Assessment Test-1 (CAT-1)", dec2.subtitle)
        assertTrue(dec2.isExam)
    }
}
