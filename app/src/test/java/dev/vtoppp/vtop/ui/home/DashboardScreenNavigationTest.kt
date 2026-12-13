package dev.vtoppp.vtop.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the dashboard route classification used by NavHost transitions and
 * the floating bar. Back-stack behavior itself is owned by the NavController:
 * tabs pop to the timeline start destination, modals pop to whatever pushed
 * them (grades to marks, upcoming to calendar), which the stack guarantees
 * by construction rather than by a hand-rolled state machine.
 */
class DashboardScreenNavigationTest {

    @Test
    fun modalRoutesAreCorrectlyIdentified() {
        assertTrue(isModalRoute("attendance"))
        assertTrue(isModalRoute("timetable"))
        assertTrue(isModalRoute("grades"))
        assertTrue(isModalRoute("upcoming"))

        assertFalse(isModalRoute("timeline"))
        assertFalse(isModalRoute("calendar"))
        assertFalse(isModalRoute("marks"))
        assertFalse(isModalRoute("settings"))
        assertFalse(isModalRoute(null))
    }

    @Test
    fun tabIndexFollowsBottomBarOrder() {
        assertEquals(0, tabIndexOfRoute("timeline"))
        assertEquals(1, tabIndexOfRoute("calendar"))
        assertEquals(2, tabIndexOfRoute("marks"))
        assertEquals(3, tabIndexOfRoute("settings"))
        assertEquals(-1, tabIndexOfRoute("attendance"))
        assertEquals(-1, tabIndexOfRoute(null))
    }

    @Test
    fun parentTabMatchesTheScreenThatPushesEachModal() {
        assertEquals(0, parentTabIndexOfRoute("attendance"))
        assertEquals(0, parentTabIndexOfRoute("timetable"))
        assertEquals(1, parentTabIndexOfRoute("upcoming"))
        assertEquals(2, parentTabIndexOfRoute("grades"))
        assertEquals(3, parentTabIndexOfRoute("settings"))
        assertEquals(0, parentTabIndexOfRoute(null))
    }
}
