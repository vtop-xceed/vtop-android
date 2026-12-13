@file:Suppress("DEPRECATION")

package dev.vtoppp.vtop.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Base64 as JavaBase64
import java.util.concurrent.CopyOnWriteArraySet
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypted replacement for the archived (deprecated) security-crypto
 * EncryptedSharedPreferences: AES-256-GCM values under an AndroidKeyStore
 * master key, SHA-256-hashed key names, typed payloads in plain private prefs.
 *
 * The deprecated library is referenced only inside [migrateLegacy] to read
 * pre-migration stores once; new writes never touch it. Removing the
 * dependency (and that reader) is a follow-up after one release of soak.
 *
 * Failure contract mirrors the old stores: [create] throws when the keystore
 * or legacy decryption is broken, so the guarded bootstraps in
 * CredentialVault/SessionStore keep their retry/fallback/reset semantics.
 */
internal class SecureSharedPreferences internal constructor(
    private val delegate: SharedPreferences,
    private val secretKey: SecretKey,
) : SharedPreferences {

    private val listeners = CopyOnWriteArraySet<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getAll(): MutableMap<String, *> {
        val out = LinkedHashMap<String, Any>()
        for ((key, value) in delegate.all) {
            val stored = value as? String ?: continue
            val plain = runCatching { decrypt(stored) }.getOrNull() ?: continue
            out[key] = decode(plain) ?: continue
        }
        return out
    }

    override fun getString(key: String, defValue: String?): String? {
        val plain = decryptOrNull(key) ?: return defValue
        return if (plain.startsWith("S")) plain.substring(1) else defValue
    }

    override fun getStringSet(key: String, defValue: MutableSet<String>?): MutableSet<String>? {
        val plain = decryptOrNull(key) ?: return defValue
        if (!plain.startsWith("T")) return defValue
        val body = plain.substring(1)
        return if (body.isEmpty()) mutableSetOf() else body.split(SET_SEPARATOR).toMutableSet()
    }

    override fun getInt(key: String, defValue: Int): Int =
        decryptOrNull(key)?.takeIf { it.startsWith("I") }?.substring(1)?.toIntOrNull() ?: defValue

    override fun getLong(key: String, defValue: Long): Long =
        decryptOrNull(key)?.takeIf { it.startsWith("L") }?.substring(1)?.toLongOrNull() ?: defValue

    override fun getFloat(key: String, defValue: Float): Float =
        decryptOrNull(key)?.takeIf { it.startsWith("F") }?.substring(1)?.toFloatOrNull() ?: defValue

    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        when (decryptOrNull(key)) {
            "B1" -> true
            "B0" -> false
            else -> defValue
        }

    override fun contains(key: String): Boolean = delegate.contains(hashKey(key))

    override fun edit(): SharedPreferences.Editor = EditorImpl()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        listeners.add(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        listeners.remove(listener)
    }

    private fun decryptOrNull(key: String): String? {
        val stored = delegate.getString(hashKey(key), null) ?: return null
        return runCatching { decrypt(stored) }.getOrNull()
    }

    private fun notifyChanged(keys: Collection<String>) {
        if (listeners.isEmpty()) return
        for (key in keys) {
            for (listener in listeners) listener.onSharedPreferenceChanged(this, key)
        }
    }

    private fun encode(value: Any?): String = when (value) {
        null -> "S"
        is String -> "S$value"
        is Int -> "I$value"
        is Long -> "L$value"
        is Boolean -> if (value) "B1" else "B0"
        is Float -> "F$value"
        is Set<*> -> "T" + value.filterIsInstance<String>().joinToString(SET_SEPARATOR)
        else -> error("Unsupported preference type ${value.javaClass}")
    }

    private fun decode(plain: String): Any? = when (plain.firstOrNull()) {
        'S' -> plain.substring(1)
        'I' -> plain.substring(1).toIntOrNull()
        'L' -> plain.substring(1).toLongOrNull()
        'B' -> plain == "B1"
        'F' -> plain.substring(1).toFloatOrNull()
        'T' -> {
            val body = plain.substring(1)
            if (body.isEmpty()) emptySet<String>() else body.split(SET_SEPARATOR).toSet()
        }
        else -> null
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val payload = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return JavaBase64.getEncoder().encodeToString(payload)
    }

    private fun decrypt(stored: String): String {
        val payload = JavaBase64.getDecoder().decode(stored)
        require(payload.size > IV_BYTES) { "truncated ciphertext" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey,
            GCMParameterSpec(TAG_BITS, payload.copyOfRange(0, IV_BYTES)),
        )
        return String(cipher.doFinal(payload.copyOfRange(IV_BYTES, payload.size)), Charsets.UTF_8)
    }

    private inner class EditorImpl : SharedPreferences.Editor {
        private var clear = false
        private val puts = LinkedHashMap<String, Any?>()
        private val removals = LinkedHashSet<String>()

        override fun putString(key: String, value: String?): SharedPreferences.Editor =
            applyPut(key, value)

        override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor =
            applyPut(key, values?.toSet())

        override fun putInt(key: String, value: Int): SharedPreferences.Editor = applyPut(key, value)

        override fun putLong(key: String, value: Long): SharedPreferences.Editor = applyPut(key, value)

        override fun putFloat(key: String, value: Float): SharedPreferences.Editor =
            applyPut(key, value)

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
            val ok = writeToDelegate()
            if (ok) notifyChanged(changedKeys())
            return ok
        }

        override fun apply() {
            writeToDelegate()
            notifyChanged(changedKeys())
        }

        private fun changedKeys(): List<String> = (puts.keys + removals).toList()

        private fun writeToDelegate(): Boolean {
            val editor = delegate.edit()
            if (clear) editor.clear()
            for (key in removals) editor.remove(hashKey(key))
            for ((key, value) in puts) {
                val hashed = hashKey(key)
                if (value == null) editor.remove(hashed) else editor.putString(hashed, encrypt(encode(value)))
            }
            return editor.commit()
        }
    }

    companion object {
        /** Alias security-crypto used by default; reused so existing keystore keys survive. */
        const val DEFAULT_ALIAS = "_androidx_security_crypto_master_key_"

        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
        private const val SET_SEPARATOR = "\u0000"

        fun create(context: Context, name: String, masterKeyAlias: String): SecureSharedPreferences {
            val appContext = context.applicationContext
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val keyExisted = keyStore.containsAlias(masterKeyAlias)
            val key = getOrCreateKey(masterKeyAlias, keyStore)
            val legacyFile = File(appContext.filesDir.parentFile, "shared_prefs/$name.xml")
            if (legacyFile.exists()) {
                try {
                    migrateLegacy(appContext, name, masterKeyAlias, key)
                } catch (e: Exception) {
                    // A just-created key can never decrypt a pre-existing legacy
                    // file: those blobs are provably unrecoverable (same test the
                    // guarded bootstraps use before resetting), so discard them
                    // instead of wedging every boot into the fallback store.
                    if (keyExisted) throw e
                    AppLog.d("secure-prefs: legacy store '$name' undecryptable under a fresh key - discarding")
                    appContext.deleteSharedPreferences(name)
                }
            }
            val delegate = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
            return SecureSharedPreferences(delegate, key)
        }

        private fun getOrCreateKey(alias: String, keyStore: KeyStore): SecretKey {
            val existing = keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry
            if (existing != null) return existing.secretKey
            val generator = KeyGenerator.getInstance(
                android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore",
            )
            generator.init(
                android.security.keystore.KeyGenParameterSpec.Builder(
                    alias,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                        android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            return generator.generateKey()
        }

        /**
         * One-shot copy from a legacy EncryptedSharedPreferences file into the new
         * format, then the legacy file is deleted. Throws when the legacy store
         * exists but cannot be decrypted, preserving the guarded-bootstrap
         * reset/fallback semantics of the callers.
         */
        private fun migrateLegacy(
            context: Context,
            name: String,
            masterKeyAlias: String,
            key: SecretKey,
        ) {
            val file = File(context.filesDir.parentFile, "shared_prefs/$name.xml")
            if (!file.exists()) return
            val legacy = EncryptedSharedPreferences.create(
                context,
                name,
                MasterKey.Builder(context, masterKeyAlias)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
            val all = legacy.all
            if (all.isEmpty()) return
            val migrated = all.filterValues {
                it is String || it is Int || it is Long || it is Boolean || it is Float || it is Set<*>
            }
            context.deleteSharedPreferences(name)
            val fresh = SecureSharedPreferences(
                context.getSharedPreferences(name, Context.MODE_PRIVATE),
                key,
            )
            fresh.edit().apply {
                for ((entryKey, value) in migrated) {
                    when (value) {
                        is String -> putString(entryKey, value)
                        is Int -> putInt(entryKey, value)
                        is Long -> putLong(entryKey, value)
                        is Boolean -> putBoolean(entryKey, value)
                        is Float -> putFloat(entryKey, value)
                        is Set<*> -> putStringSet(entryKey, value.filterIsInstance<String>().toMutableSet())
                    }
                }
            }
            AppLog.d("secure-prefs: migrated legacy store '$name' (${migrated.size} entries)")
        }

        private fun hashKey(key: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(key.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        /** Test seam: plain AES key without AndroidKeyStore. */
        internal fun plainKeyForTest(): SecretKeySpec {
            val generator = KeyGenerator.getInstance("AES")
            generator.init(256)
            return SecretKeySpec(generator.generateKey().encoded, "AES")
        }
    }
}
