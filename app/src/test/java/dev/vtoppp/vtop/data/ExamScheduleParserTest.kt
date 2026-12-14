package dev.vtoppp.vtop.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ExamScheduleParserTest {

    @Test
    fun parsesThirteenColumnVitbTableWithVenueAndTbaPlaceholders() {
        val html = """
            <div class="col-sm-12">
                <table class="customTable">
                    <tr>
                        <td>S.No.</td><td>Course Code</td><td>Course Title</td><td>Course Type</td>
                        <td>Class ID</td><td>Slot</td><td>Exam Date</td><td>Exam Session</td>
                        <td>Reporting Time</td><td>Exam Time</td><td>Venue</td>
                        <td>Seat Location</td><td>Seat No.</td>
                    </tr>
                    <tr><td colspan="13">MT</td></tr>
                    <tr>
                        <td>1</td><td>CSE3006</td><td>Computer Networks</td><td>ETH</td>
                        <td>BL2026270500123</td><td>A11+A12</td><td>18-Dec-2026</td><td>FN</td>
                        <td>09:30 AM</td><td>10:00 AM - 11:30 AM</td><td>AB02-320</td>
                        <td>R4C2</td><td>14</td>
                    </tr>
                    <tr>
                        <td>2</td><td>MAT2003</td><td>Applied Linear Algebra</td><td>TH</td>
                        <td>BL2026270500124</td><td>B11+B12</td><td>21-Dec-2026</td><td>AN</td>
                        <td>-</td><td>02:00 PM - 03:30 PM</td><td>Not Allotted</td>
                        <td>-</td><td>N/A</td>
                    </tr>
                </table>
            </div>
        """.trimIndent()

        assertTrue(ExamScheduleParser.isValidResponse(html))
        val entries = ExamScheduleParser.parse(html, "24BCY10147", "BL20262705")
        assertEquals(2, entries.size)

        val first = entries[0]
        assertEquals("MT", first.examType)
        assertEquals("CSE3006", first.courseCode)
        assertEquals("Computer Networks", first.courseTitle)
        assertEquals("A11+A12", first.slot)
        assertEquals("2026-12-18", first.examDate)
        assertEquals("FN", first.examSession)
        assertEquals("09:30 AM", first.reportingTime)
        assertEquals("10:00 AM - 11:30 AM", first.examTime)
        assertEquals("AB02-320", first.venue)
        assertEquals("R4C2", first.seatLocation)
        assertEquals("14", first.seatNo)

        val second = entries[1]
        assertEquals("2026-12-21", second.examDate)
        assertEquals("", second.reportingTime)
        assertEquals("", second.venue)
        assertEquals("", second.seatLocation)
        assertEquals("", second.seatNo)
    }

    @Test
    fun parsesTwelveColumnTableWithoutReportingTime() {
        val html = """
            <table>
                <thead>
                    <tr>
                        <td>S.No.</td><td>Course Code</td><td>Course Title</td><td>Course Type</td>
                        <td>Class ID</td><td>Slot</td><td>Exam Date</td><td>Exam Session</td>
                        <td>Exam Time</td><td>Venue</td><td>Seat Location</td><td>Seat No.</td>
                    </tr>
                </thead>
                <tbody>
                    <tr><td colspan="12">CAT1</td></tr>
                    <tr>
                        <td>1</td><td>ITE403</td><td>Network Administration</td><td>ETH</td>
                        <td>VL2017181002130</td><td>A2+TA2</td><td>19-Aug-2017</td><td>AN</td>
                        <td>14:00 PM - 15:30 PM</td><td>SJT127</td><td>R4C2</td><td>8</td>
                    </tr>
                </tbody>
            </table>
        """.trimIndent()

        val entries = ExamScheduleParser.parse(html, "24BCY10147", "BL20262705")
        assertEquals(1, entries.size)
        val e = entries.single()
        assertEquals("CAT1", e.examType)
        assertEquals("2017-08-19", e.examDate)
        assertEquals("", e.reportingTime)
        assertEquals("14:00 PM - 15:30 PM", e.examTime)
        assertEquals("SJT127", e.venue)
        assertEquals("8", e.seatNo)

        val (start, end) = ExamScheduleParser.parseTimeRange(e.examTime)
        assertEquals(LocalTime.of(14, 0), start)
        assertEquals(LocalTime.of(15, 30), end)
    }

    @Test
    fun handlesEmptyScheduleAndRejectsBogusHtml() {
        assertFalse(ExamScheduleParser.isValidResponse("<html><body>500 Error</body></html>"))
        assertTrue(ExamScheduleParser.isValidResponse("<div>No Records Found</div>"))
        assertTrue(ExamScheduleParser.parse("<div>No Records Found</div>", "24BCY10147").isEmpty())
    }

    @Test
    fun parsesRoomAndRowColSeatWithAbbreviatedHeadersAndFormatsSeatSummary() {
        val html = """
            <table class="customTable">
                <tr>
                    <td>S.No.</td><td>Course Code</td><td>Course Title</td><td>Course Type</td>
                    <td>Class ID</td><td>Slot</td><td>Exam Date</td><td>Exam Session</td>
                    <td>Reporting Time</td><td>Exam Time</td><td>Venue</td>
                    <td>Seat Loc</td><td>Seat No.</td>
                </tr>
                <tr><td colspan="13">CAT1</td></tr>
                <tr>
                    <td>1</td><td>PLA1004</td><td>Competitive Coding Practices</td><td>SS</td>
                    <td>BL2026270500100</td><td>F1+F2</td><td>15-Dec-2026</td><td>AN</td>
                    <td>01:45 PM</td><td>02:00 PM - 03:30 PM</td><td>ab-02 214</td>
                    <td>r2c4</td><td>-</td>
                </tr>
                <tr>
                    <td>2</td><td>CSE3006</td><td>Computer Networks</td><td>ETH</td>
                    <td>BL2026270500101</td><td>A21+A22</td><td>16-Dec-2026</td><td>FN</td>
                    <td>09:15 AM</td><td>09:30 AM - 11:00 AM</td><td>Not Yet Allotted</td>
                    <td>r3c1</td><td>18</td>
                </tr>
            </table>
        """.trimIndent()

        val entries = ExamScheduleParser.parse(html, "24BCY10147", "BL20262705")
        assertEquals(2, entries.size)

        val first = entries[0]
        assertEquals("ab-02 214", first.venue)
        assertEquals("r2c4", first.seatLocation)
        assertEquals("", first.seatNo)
        assertEquals("r2c4", dev.vtoppp.vtop.ui.home.formatExamSeatSummary(first.seatNo, first.seatLocation))

        val second = entries[1]
        assertEquals("", second.venue)
        assertEquals("r3c1", second.seatLocation)
        assertEquals("18", second.seatNo)
        assertEquals("Seat 18 · r3c1", dev.vtoppp.vtop.ui.home.formatExamSeatSummary(second.seatNo, second.seatLocation))
        assertEquals("Seat r2c4", dev.vtoppp.vtop.ui.home.formatExamSeatSummary("r2c4", ""))
    }
}
