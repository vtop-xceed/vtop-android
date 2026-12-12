package dev.vtoppp.vtop.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * T20.6 [SessionCacheLruTest] — save/load round-trip, prune-24 (newest wins),
 * blank→null, and endpoint→slug collision pinning, via the T19
 * [SessionCache.init] root-file seam (pure JVM).
 */
class SessionCacheLruTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Before
    fun resetRoot() {
        // Fresh cache root per test; the object is process-global.
        SessionCache.init(tmp.newFolder("cache"))
    }

    @Test
    fun saveLoadRoundTripReturnsHtmlAndSavedAt() {
        SessionCache.save("studentsRecord/StudentProfileAllView", "<html>profile body</html>")

        val (html, savedAt) = SessionCache.load("studentsRecord/StudentProfileAllView")!!

        assertEquals("<html>profile body</html>", html)
        assertTrue(savedAt > 0)
    }

    @Test
    fun blankHtmlLoadReturnsNull() {
        SessionCache.save("divider", "   ")
        assertNull(SessionCache.load("divider"))
    }

    @Test
    fun unknownEndpointReturnsNull() {
        assertNull(SessionCache.load("never/saved"))
    }

    @Test
    fun pruneKeepsOnlyThe128NewestEntries() {
        val firstBatch = (1..128).map { "sec%03d".format(it) }
        firstBatch.forEach { SessionCache.save(it, "<html>$it</html>") }

        // Assign strictly increasing, second-aligned mtimes strictly older than now
        // before adding #129 and #130 so prune() evicts #1 and #2 deterministically.
        val root = tmp.root.resolve("cache")
        val byName = root.listFiles()!!.associateBy { it.name }
        val baseMs = (System.currentTimeMillis() / 1_000L - 1_000L) * 1_000L
        firstBatch.forEachIndexed { idx, ep ->
            byName.getValue("$ep.html").setLastModified(baseMs + idx * 1_000L)
        }

        SessionCache.save("sec129", "<html>sec129</html>")
        SessionCache.save("sec130", "<html>sec130</html>")

        // Oldest two are gone; the 128 newest survive.
        for (i in 1..2) {
            val ep = "sec%03d".format(i)
            assertNull("$ep should be pruned", SessionCache.load(ep))
        }
        for (i in 3..128) {
            val ep = "sec%03d".format(i)
            val loaded = SessionCache.load(ep)
            assertEquals("<html>$ep</html>", loaded?.first)
        }
        assertEquals("<html>sec129</html>", SessionCache.load("sec129")?.first)
        assertEquals("<html>sec130</html>", SessionCache.load("sec130")?.first)
    }

    @Test
    fun slugCollisionOverwritesTheOlderFile() {
        // "a b" and "a?b" share the alnum slug → same file, second wins.
        SessionCache.save("ab", "old")
        SessionCache.save("a b", "newer")
        SessionCache.save("a-b", "newest")

        val loaded = SessionCache.load("a*b")  // slugs to "ab"

        assertEquals("newest", loaded?.first)
        assertEquals("newest", SessionCache.load("ab")?.first)
    }
}
