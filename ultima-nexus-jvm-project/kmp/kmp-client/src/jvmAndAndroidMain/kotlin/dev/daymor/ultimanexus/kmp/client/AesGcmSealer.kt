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

import java.security.GeneralSecurityException
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Where an [AesGcmSealer] gets its key.
 *
 * Separate from the sealer so the Android Keystore (non-exportable hardware key) and a software key in a test are
 * interchangeable.
 */
public interface KmpSealingKeys {

    /** @return the key, generating it when none exists yet. */
    public fun obtain(): SecretKey

    /** @return the key, or `null` when it is gone (never generates one). */
    public fun existing(): SecretKey?
}

/**
 * AES-256-GCM [KmpSealer]. Sealed form: `nonce (12 bytes) || ciphertext || tag (16 bytes)`.
 *
 * The nonce is chosen by the cipher at random for every seal (the Android Keystore insists on that), so one key can
 * seal many tokens. Any failure to open (bad tag, wrong context, missing or invalidated key, provider error) is `null`.
 *
 * @property keys supplies the key.
 */
public class AesGcmSealer(private val keys: KmpSealingKeys) : KmpSealer {

    override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(Cipher.ENCRYPT_MODE, keys.obtain())
        cipher.updateAAD(associatedData)

        return cipher.iv + cipher.doFinal(plaintext)
    }

    override fun open(sealed: ByteArray, associatedData: ByteArray): ByteArray? {
        if (sealed.size < NONCE_BYTES + TAG_BYTES) {
            return null
        }

        return try {
            val key = keys.existing() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)

            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BYTES * 8, sealed, 0, NONCE_BYTES))
            cipher.updateAAD(associatedData)
            cipher.doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES)
        } catch (_: GeneralSecurityException) {
            // Includes AEADBadTagException and the Keystore's KeyPermanentlyInvalidatedException.
            null
        } catch (_: ProviderException) {
            // The Keystore reports a lost or unusable key this way on some devices.
            null
        }
    }

    private companion object {

        /** AES in GCM mode, no padding. */
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        /** The GCM nonce length. */
        private const val NONCE_BYTES = 12

        /** The GCM tag length. */
        private const val TAG_BYTES = 16
    }
}
