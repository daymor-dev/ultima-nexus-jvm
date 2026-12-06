/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.kmp.client

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.IvParameterSpec
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Keeps a token encrypted under a hardware-backed key that only a biometric confirmation can use.
 *
 * This is what makes a biometric gate more than a dialog. The key lives in the Android Keystore, is marked as requiring
 * user authentication for every use, and never leaves it — so the ciphertext on disk is unreadable without a fresh
 * confirmation. An attacker who patches out the prompt is left holding bytes; one who reads the application's private
 * directory gets the same.
 *
 * Wrapping this in [BiometricTokenStore] is redundant and costs a second prompt: the confirmation here is enforced by
 * the key itself, not arranged around it.
 *
 * When the device's enrolled biometrics change, Android permanently invalidates the key. That is the correct behaviour
 * — a newly enrolled finger must not open what the previous one locked — and it means the stored token becomes
 * unreadable. [read] treats that as "no token held" and clears the ciphertext, so the application signs in again
 * instead of failing forever.
 *
 * ```kotlin
 * val store = AndroidKeystoreTokenStore(context)
 * ```
 *
 * @property context used to reach the application's private preferences.
 * @property keyAlias the Keystore entry the token is encrypted under.
 */
public class AndroidKeystoreTokenStore(context: Context, private val keyAlias: String = DEFAULT_KEY_ALIAS) :
    KmpTokenStore {

    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override suspend fun read(): KmpToken? =
        withContext(Dispatchers.IO) {
            val stored = preferences.getString(TOKEN_KEY, null) ?: return@withContext null
            val separator = stored.indexOf(IV_SEPARATOR)

            if (separator <= 0) {
                return@withContext null
            }

            val iv = Base64.decode(stored.substring(0, separator), Base64.NO_WRAP)
            val ciphertext = Base64.decode(stored.substring(separator + 1), Base64.NO_WRAP)

            try {
                val cipher = cipher().apply { init(Cipher.DECRYPT_MODE, existingKey(), IvParameterSpec(iv)) }
                val held = Json.decodeFromString<HeldToken>(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
                KmpToken(
                    held.accessToken,
                    held.refreshToken,
                    held.expiresAtEpochSeconds?.let(Instant::fromEpochSeconds),
                )
            } catch (invalidated: KeyPermanentlyInvalidatedException) {
                // Enrolled biometrics changed, so the key is gone for good. Dropping the unreadable
                // ciphertext turns a permanent failure into an ordinary "please sign in again".
                clear()
                null
            }
        }

    override suspend fun write(token: KmpToken): Unit =
        withContext(Dispatchers.IO) {
            val cipher = cipher().apply { init(Cipher.ENCRYPT_MODE, newKey()) }
            val held =
                Json.encodeToString(HeldToken(token.accessToken, token.refreshToken, token.expiresAt?.epochSeconds))
            val ciphertext = cipher.doFinal(held.toByteArray(Charsets.UTF_8))
            val encoded =
                Base64.encodeToString(cipher.iv, Base64.NO_WRAP) +
                    IV_SEPARATOR +
                    Base64.encodeToString(ciphertext, Base64.NO_WRAP)

            preferences.edit().putString(TOKEN_KEY, encoded).apply()
        }

    override suspend fun clear(): Unit =
        withContext(Dispatchers.IO) {
            preferences.edit().remove(TOKEN_KEY).apply()
            keystore().takeIf { it.containsAlias(keyAlias) }?.deleteEntry(keyAlias)
        }

    private fun keystore(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun cipher(): Cipher = Cipher.getInstance(TRANSFORMATION)

    private fun existingKey(): SecretKey = keystore().getKey(keyAlias, null) as SecretKey

    // Regenerated on every write rather than reused: a new token is a new secret, and rotating the
    // key means a captured ciphertext cannot be replayed against the next one.
    private fun newKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)

        generator.init(
            KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                .setUserAuthenticationRequired(true)
                // Zero seconds means "confirm for every single use", which is the point: a validity
                // window would leave the token readable for that long after one prompt.
                .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                .setInvalidatedByBiometricEnrollment(true)
                .build()
        )
        return generator.generateKey()
    }

    /**
     * The token as it is stored.
     *
     * A declared shape rather than the raw access token, because [KmpToken] carries a refresh token too: writing only
     * the access token would silently drop it and turn every restart into a full sign-in.
     *
     * @property accessToken the credential sent with each request.
     * @property refreshToken the credential that renews it, when the server issued one.
     * @property expiresAtEpochSeconds when the access token stops being accepted. Stored so a token restored on a cold
     *   start knows its own age; a token read back without it would be treated as never expiring.
     */
    @Serializable
    private data class HeldToken(
        val accessToken: String,
        val refreshToken: String? = null,
        val expiresAtEpochSeconds: Long? = null,
    )

    private companion object {

        /** The Keystore provider holding the key. */
        private const val KEYSTORE = "AndroidKeyStore"

        /** AES-CBC with PKCS#7, the pairing the Keystore supports for a biometric-bound key. */
        private const val TRANSFORMATION = "AES/CBC/PKCS7Padding"

        /** The default Keystore entry name. */
        const val DEFAULT_KEY_ALIAS = "ultima-nexus.token"

        /** The private preferences file the ciphertext is kept in. */
        private const val PREFERENCES_NAME = "ultima-nexus.credentials"

        /** The preference holding the encoded token. */
        private const val TOKEN_KEY = "token"

        /** Separates the initialisation vector from the ciphertext; absent from Base64 output. */
        private const val IV_SEPARATOR = ':'
    }
}
