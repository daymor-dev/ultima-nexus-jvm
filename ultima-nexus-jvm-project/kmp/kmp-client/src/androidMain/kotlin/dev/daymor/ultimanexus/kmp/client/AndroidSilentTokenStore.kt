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
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.Dispatchers

/**
 * The Android Keystore key an [AesGcmSealer] uses: AES-256-GCM, non-exportable, no user-authentication requirement.
 *
 * @property alias the Keystore entry.
 * @property requireUnlockedDevice when `true` the key works only while the device is unlocked (API 28+). Safer at rest,
 *   but a background renewal while the screen is locked then reads and writes nothing.
 */
internal class AndroidKeystoreKeys(private val alias: String, private val requireUnlockedDevice: Boolean) :
    KmpSealingKeys {

    init {
        require(!requireUnlockedDevice || Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            "requireUnlockedDevice needs API 28 or newer"
        }
    }

    override fun obtain(): SecretKey {
        val held =
            try {
                existing()
            } catch (_: GeneralSecurityException) {
                // A key the device can no longer use (invalidated, corrupted) is replaced: the data it sealed is
                // unreadable already, and keeping it would make every later write fail too.
                discard()
                null
            } catch (_: ProviderException) {
                discard()
                null
            }

        return held ?: generate()
    }

    private fun discard() {
        keystore().deleteEntry(alias)
    }

    override fun existing(): SecretKey? = keystore().getKey(alias, null) as SecretKey?

    private fun generate(): SecretKey {
        val spec =
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .apply {
                    if (requireUnlockedDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        setUnlockedDeviceRequired(true)
                    }
                }
                .build()

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply { init(spec) }.generateKey()
    }

    private fun keystore(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private companion object {

        /** The Keystore provider. */
        private const val KEYSTORE = "AndroidKeyStore"

        /** AES-256. */
        private const val KEY_BITS = 256
    }
}

/** What a store name may contain: it becomes part of a file name and a Keystore alias, so no separators. */
private val STORE_NAME = Regex("[A-Za-z0-9._-]{1,64}")

private fun checkedName(name: String): String {
    require(STORE_NAME.matches(name) && name != "." && name != "..") {
        "A store name is 1-64 letters, digits, dot, dash or underscore"
    }

    return name
}

/**
 * A silent, persistent [KmpTokenStore] for Android: the token is sealed with AES-256-GCM under a non-exportable Android
 * Keystore key and kept in a private no-backup file. Reads and writes never prompt, so a background session renewal
 * works; for a store that needs a biometric per read use [AndroidKeystoreTokenStore].
 *
 * Replaces the deprecated `androidx.security:security-crypto` (`EncryptedSharedPreferences`). A key that is lost
 * (uninstall/restore, factory reset, a device that drops keys) leaves the file unreadable; the store then reads as
 * empty and the next write starts over with a new key.
 *
 * ```kotlin
 * val store: KmpTokenStore = AndroidSilentTokenStore(context)
 * ```
 *
 * @param context any context; the application context is used.
 * @param name names the store: the file name, the Keystore alias suffix and the authenticated context. Letters, digits,
 *   dot, dash and underscore only, at most 64.
 * @param requireUnlockedDevice when `true` the key is usable only while the device is unlocked (API 28+).
 */
public class AndroidSilentTokenStore
@JvmOverloads
public constructor(context: Context, name: String = "default", requireUnlockedDevice: Boolean = false) :
    KmpTokenStore by SealedTokenStore(
        sealer = AesGcmSealer(AndroidKeystoreKeys("ultima-nexus.silent.${checkedName(name)}", requireUnlockedDevice)),
        storage = FileBlobStorage(File(context.applicationContext.noBackupFilesDir, "ultima-nexus.silent.$name.bin")),
        name = name,
        context = Dispatchers.IO,
    )
