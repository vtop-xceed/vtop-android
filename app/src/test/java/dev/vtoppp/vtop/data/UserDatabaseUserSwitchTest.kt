package dev.vtoppp.vtop.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDatabaseUserSwitchTest {

    @Test
    fun writerAcceptedGuardsByActiveUser() {
        assertTrue(UserDatabase.writerAccepted(active = null, writer = "A"))
        assertTrue(UserDatabase.writerAccepted(active = "A", writer = "A"))
        assertTrue(UserDatabase.writerAccepted(active = "A", writer = null))
        assertTrue(UserDatabase.writerAccepted(active = "A", writer = ""))
        assertFalse(UserDatabase.writerAccepted(active = "B", writer = "A"))
    }

    @Test
    fun activateUserSwitchesAndClears() {
        try {
            UserDatabase.activateUser("A200")
            assertEquals("A200", UserDatabase.activeRegNoFlow.value)
            assertNull(UserDatabase.profileFlow.value)
            assertTrue(UserDatabase.attendanceFlow.value.isEmpty())
            assertTrue(UserDatabase.semestersFlow.value.isEmpty())

            // Same-user activation is a no-op: active id and flows untouched.
            UserDatabase.activateUser("A200")
            assertEquals("A200", UserDatabase.activeRegNoFlow.value)

            UserDatabase.activateUser("B200")
            assertEquals("B200", UserDatabase.activeRegNoFlow.value)
            assertNull(UserDatabase.profileFlow.value)
            assertTrue(UserDatabase.semestersFlow.value.isEmpty())
            assertNull(UserDatabase.calendarSemesterIdFlow.value)
            assertNull(UserDatabase.activeSemesterIdFlow.value)
        } finally {
            UserDatabase.activateUser(null)
        }
        assertNull(UserDatabase.activeRegNoFlow.value)
    }

    @Test
    fun formatSemesterNameNormalizesCasingAndSuffix() {
        assertEquals("Interim Semester 2025-26", formatSemesterName("INTERIM SEMESTER 2025-26 - BPL"))
        assertEquals("Winter Semester 2026-27", formatSemesterName("Winter Semester 2026-27 - BPL"))
        assertEquals("Fall Semester 2024-25", formatSemesterName("  FALL   SEMESTER 2024-25  "))
        assertEquals("", formatSemesterName("   "))
    }
}
