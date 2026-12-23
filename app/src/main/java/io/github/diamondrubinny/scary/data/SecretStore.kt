// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Small secrets (the user's TMDB key) encrypted with AES-256-GCM. The AES key lives in the Android Keystore
 * and never leaves it; only the ciphertext is stored. Values are never logged.
 *
 * A stored secret is removed only when it can never be read again: its key was invalidated for good, or the
 * ciphertext does not belong to the key. A Keystore that fails for a moment (busy, not ready after a restart), or
 * that finds no key just now, leaves the secret where it is, to be read the next time.
 */
class SecretStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun read(name: String): String? {
        val stored = prefs.getString(name, null) ?: return null
        return try {
            val (ivText, dataText) = stored.split(':', limit = 2).takeIf { it.size == 2 } ?: return null
            val key = existingKey()
            if (key == null) {
                // No key just now. A Keystore that fails for a moment can look like this, so the secret stays: if
                // the key is gone for good, the next write makes a new one and replaces what is stored.
                Log.w(TAG, "No key for a stored secret just now; keeping the secret")
                return null
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, Base64.decode(ivText, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(dataText, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (e: AEADBadTagException) {
            Log.w(TAG, "Stored secret does not belong to this key; removing it")
            remove(name)
            null
        } catch (e: KeyPermanentlyInvalidatedException) {
            Log.w(TAG, "The key of a stored secret was invalidated for good; removing the secret")
            remove(name)
            null
        } catch (e: GeneralSecurityException) {
            // The Keystore could not do it now. The secret stays; the caller goes without it until the next read.
            Log.w(TAG, "Stored secret could not be read now: ${e.javaClass.simpleName}")
            null
        } catch (e: ProviderException) {
            Log.w(TAG, "The Keystore did not answer: ${e.javaClass.simpleName}")
            null
        } catch (e: IllegalArgumentException) {
            remove(name)
            null
        }
    }

    /** Returns false if the device could not encrypt; nothing is stored in that case. */
    fun write(name: String, value: String): Boolean = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP)
        prefs.edit { putString(name, encoded) }
        true
    } catch (e: GeneralSecurityException) {
        Log.w(TAG, "Could not encrypt secret: ${e.javaClass.simpleName}")
        false
    } catch (e: ProviderException) {
        Log.w(TAG, "The Keystore did not answer: ${e.javaClass.simpleName}")
        false
    }

    fun remove(name: String) = prefs.edit { remove(name) }

    /** The key when the Keystore has one; null when it has none. */
    private fun existingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        return (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
    }

    /** The key, made on first use. One at a time: two writers at once would each make a key, and one would win. */
    private fun key(): SecretKey = synchronized(LOCK) {
        existingKey() ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        val LOCK = Any()
        const val TAG = "SecretStore"
        const val FILE = "secrets"
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "scary_secrets_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
