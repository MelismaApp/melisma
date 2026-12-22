package com.melisma.app.settings

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the backup passphrase, so a backup written without anybody present does not need typing.
 *
 * The passphrase is what protects a backup file, and it has to stay something the person knows:
 * a key this device holds cannot be what opens the file, because the device is the thing the
 * backup exists to survive. An Android Keystore key does not outlive an uninstall, so a file
 * encrypted under one would be unreadable on the phone that most needs to read it.
 *
 * So the two jobs are split. The passphrase still protects the file, and is still the only thing
 * that opens one on a new phone. This stores a copy of it, wrapped by a Keystore key, purely so the
 * automatic copy can be written while nobody is looking.
 *
 * It adds little exposure: the tokens a backup carries are already in the preferences file beside
 * this one, so anything that can read the wrapped passphrase can read the tokens directly. What
 * the passphrase defends is the file after it has left the app, which is where it matters.
 */
internal class PassphraseVault(
    private val store: SharedPreferences,
    /**
     * Wraps and unwraps bytes. The real one is the device's Keystore; a test supplies its own,
     * because no unit test has a Keystore and the behaviour worth checking is what this class does
     * around the cipher, not the cipher.
     */
    private val crypto: Crypto = Keystore(),
) {

    interface Crypto {
        /** [plain] sealed, or null when this device cannot. */
        fun seal(plain: ByteArray): ByteArray?

        /**
         * [sealed] opened, or null when it never will be: the key is gone, or was another one.
         * Throws when it cannot be opened just now, which says nothing about later.
         */
        fun open(sealed: ByteArray): ByteArray?
    }

    /** The passphrase to use without asking, or null when none has been kept. */
    fun remembered(): String? {
        val stored = store.getString(KEY, null)?.takeIf { it.isNotBlank() } ?: return null
        val sealed = runCatching { Base64.decode(stored, Base64.NO_WRAP) }.getOrDefault(ByteArray(0))
        val opened = runCatching { crypto.open(sealed) }.getOrElse { return null }
            // A key the device has thrown away — after a restore, or a lock-screen change on some
            // phones. The copy is useless now, so it goes rather than being tried again daily.
            ?: run { forget(); return null }
        return String(opened, Charsets.UTF_8)
    }

    /** Keep [passphrase] for later, and say whether it could be. When not, any earlier one stands. */
    fun remember(passphrase: String): Boolean {
        if (passphrase.isBlank()) return false
        val sealed = runCatching { crypto.seal(passphrase.toByteArray(Charsets.UTF_8)) }.getOrNull()
            ?: return false
        val before = store.getString(KEY, null)
        if (store.edit().putString(KEY, Base64.encodeToString(sealed, Base64.NO_WRAP)).commit()) return true
        // A failed commit still changes the copy in memory, which would be used until the app
        // restarted and then be gone.
        store.edit().putString(KEY, before).commit()
        return false
    }

    fun forget() {
        store.edit().remove(KEY).commit()
    }

    val isRemembered: Boolean get() = store.contains(KEY)

    /** AES-GCM under a key the device generates and keeps, never leaving it. */
    private class Keystore : Crypto {

        override fun seal(plain: ByteArray): ByteArray? = runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            // The IV goes in front: it is not a secret, and it has to come back with the bytes.
            cipher.iv + cipher.doFinal(plain)
        }.getOrNull()

        override fun open(sealed: ByteArray): ByteArray? {
            if (sealed.size <= IV_BYTES) return null
            // Never a new key here: it could not open anything, and would hide that the old one went.
            val key = existingKey() ?: return null
            return try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
                cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
            } catch (_: KeyPermanentlyInvalidatedException) {
                null
            } catch (_: AEADBadTagException) {
                null
            }
        }

        private fun existingKey(): SecretKey? {
            val keystore = KeyStore.getInstance(PROVIDER).apply { load(null) }
            return (keystore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        }

        /** The app's own key, made once. Not bound to the lock screen: a backup runs unattended. */
        private fun key(): SecretKey {
            existingKey()?.let { return it }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply {
                init(
                    KeyGenParameterSpec.Builder(
                        ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(KEY_BITS)
                        .build(),
                )
            }.generateKey()
        }

        private companion object {
            const val PROVIDER = "AndroidKeyStore"
            const val ALIAS = "melisma-backup-passphrase"
            const val TRANSFORMATION = "AES/GCM/NoPadding"
            const val KEY_BITS = 256
            const val TAG_BITS = 128
            const val IV_BYTES = 12
        }
    }

    private companion object {
        /** Lives in the credentials file, which no backup rule includes. */
        const val KEY = "backup_passphrase"
    }
}
