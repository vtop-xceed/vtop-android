package dev.vtoppp.vtop.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecureSharedPreferencesTest {

    @Test
    @Suppress("DEPRECATION")
    fun defaultAliasMatchesLegacyLibraryAlias() {
        // Pin against typos: a wrong alias makes legacy stores look keyless and
        // the migration discards them (caught on device 2026-12-14).
        assertEquals(
            androidx.security.crypto.MasterKey.DEFAULT_MASTER_KEY_ALIAS,
            SecureSharedPreferences.DEFAULT_ALIAS,
        )
    }

    private class FakeDelegate : SharedPreferences {
        val map = LinkedHashMap<String, Any?>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(map)
        override fun getString(key: String, defValue: String?): String? = map[key] as? String ?: defValue
        override fun getStringSet(key: String, defValue: MutableSet<String>?): MutableSet<String>? =
            (map[key] as? Set<*>)?.filterIsInstance<String>()?.toMutableSet() ?: defValue
        override fun getInt(key: String, defValue: Int): Int = map[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long): Long = map[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = map[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = FakeEditor()
        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener,
        ) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener,
        ) = Unit

        private inner class FakeEditor : SharedPreferences.Editor {
            private var clear = false
            private val puts = LinkedHashMap<String, Any?>()
            private val removals = mutableSetOf<String>()
            override fun putString(key: String, value: String?): SharedPreferences.Editor =
                applyPut(key, value)
            override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor =
                applyPut(key, values?.toSet())
            override fun putInt(key: String, value: Int): SharedPreferences.Editor = applyPut(key, value)
            override fun putLong(key: String, value: Long): SharedPreferences.Editor = applyPut(key, value)
            override fun putFloat(key: String, value: Float): SharedPreferences.Editor = applyPut(key, value)
            override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor =
                applyPut(key, value)

            private fun applyPut(key: String, value: Any?): SharedPreferences.Editor {
                removals.remove(key)
                puts[key] = value
                return this
            }

            override fun remove(key: String): SharedPreferences.Editor {
                puts.remove(key)
                removals.add(key)
                return this
            }

            override fun clear(): SharedPreferences.Editor {
                clear = true
                puts.clear()
                removals.clear()
                return this
            }

            override fun commit(): Boolean {
                flush()
                return true
            }

            override fun apply() = flush()

            private fun flush() {
                if (clear) map.clear()
                for (key in removals) map.remove(key)
                for ((key, value) in puts) {
                    if (value == null) map.remove(key) else map[key] = value
                }
            }
        }
    }

    private fun newStore(delegate: FakeDelegate = FakeDelegate()): Pair<SecureSharedPreferences, FakeDelegate> =
        SecureSharedPreferences(delegate, SecureSharedPreferences.plainKeyForTest()) to delegate

    @Test
    fun roundTripsAllTypes() {
        val (prefs, _) = newStore()
        prefs.edit()
            .putString("user", "24BCY10147")
            .putString("pass", "s3cret!")
            .putInt("attempts", 3)
            .putLong("until", 1797169881486L)
            .putBoolean("gated", true)
            .putFloat("ratio", 0.75f)
            .putStringSet("tags", mutableSetOf("a", "b"))
            .apply()

        assertEquals("24BCY10147", prefs.getString("user", null))
        assertEquals("s3cret!", prefs.getString("pass", null))
        assertEquals(3, prefs.getInt("attempts", 0))
        assertEquals(1797169881486L, prefs.getLong("until", 0L))
        assertTrue(prefs.getBoolean("gated", false))
        assertEquals(0.75f, prefs.getFloat("ratio", 0f), 0.0001f)
        assertEquals(setOf("a", "b"), prefs.getStringSet("tags", null))
        assertTrue(prefs.contains("user"))
    }

    @Test
    fun valuesAreEncryptedAtRestAndKeysHashed() {
        val (prefs, delegate) = newStore()
        prefs.edit().putString("vtop_pass", "hunter2").apply()

        assertFalse(delegate.map.containsKey("vtop_pass"))
        assertTrue(delegate.map.values.none { (it as? String)?.contains("hunter2") == true })
        assertEquals("hunter2", prefs.getString("vtop_pass", null))
    }

    @Test
    fun wrongTypeAndCorruptValuesFallBackToDefaults() {
        val (prefs, delegate) = newStore()
        prefs.edit().putInt("n", 7).apply()
        assertEquals(-1, prefs.getInt("missing", -1))
        assertEquals("d", prefs.getString("n", "d"))

        // Corrupt the stored ciphertext: reads must degrade, not throw.
        val storedKey = delegate.map.keys.single()
        delegate.map[storedKey] = "not!base64"
        assertEquals("d", prefs.getString("n", "d"))
        assertEquals(-1, prefs.getInt("n", -1))
    }

    @Test
    fun removeAndClearWork() {
        val (prefs, _) = newStore()
        prefs.edit().putString("a", "1").putString("b", "2").apply()
        prefs.edit().remove("a").apply()
        assertFalse(prefs.contains("a"))
        assertEquals("2", prefs.getString("b", null))

        assertTrue(prefs.edit().putString("c", "3").commit())
        prefs.edit().clear().apply()
        assertFalse(prefs.contains("b"))
        assertFalse(prefs.contains("c"))
    }
}
