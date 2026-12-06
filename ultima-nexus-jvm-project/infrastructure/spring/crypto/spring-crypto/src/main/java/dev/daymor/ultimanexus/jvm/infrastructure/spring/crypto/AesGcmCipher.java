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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.crypto;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-GCM encrypt / decrypt primitive used by the framework's
 * field-level encryption {@link jakarta.persistence.AttributeConverter}
 * implementations.
 *
 * <p>
 * 2026 best-practice invariants:
 * </p>
 * <ul>
 * <li>Each call to {@link #encrypt(byte[])} generates a fresh
 * 96-bit IV from {@link SecureRandom} — reusing an IV with the
 * same key breaks GCM's confidentiality guarantee.</li>
 * <li>The IV is prefixed to the ciphertext, then Base64-encoded.
 * This keeps the database column a single {@code VARCHAR} /
 * {@code TEXT} with no auxiliary IV column to maintain.</li>
 * <li>A 128-bit authentication tag is appended by GCM — any
 * tampering with the ciphertext causes {@link #decrypt(String)}
 * to throw before returning plaintext.</li>
 * <li>The cipher key must be 128, 192, or 256 bits (16 / 24 / 32
 * bytes). The key comes from the Spring environment and is never
 * hardcoded — sourced from Vault, AWS Secrets Manager, KMS, or an
 * equivalent secret store at application startup.</li>
 * </ul>
 *
 * {@snippet :
 * byte[] key = ...; // 32 bytes from Spring env / KMS / Vault
 * AesGcmCipher cipher = new AesGcmCipher(key);
 *
 * String encoded = cipher.encrypt("secret".getBytes(StandardCharsets.UTF_8));
 * byte[] plaintext = cipher.decrypt(encoded);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AesGcmCipher {

    /** The AES-GCM cipher transformation. */
    public static final String AES_GCM_NO_PADDING = "AES/GCM/NoPadding";

    /** The AES key algorithm. */
    public static final String AES_ALGORITHM = "AES";

    /** The IV length in bytes (96 bits — GCM's recommended size). */
    public static final int IV_LENGTH_BYTES = 12;

    /** The authentication tag length in bits (128 — GCM maximum). */
    public static final int TAG_LENGTH_BITS = 128;

    /** The allowed AES key lengths in bytes: 128, 192, 256 bits. */
    private static final int[] ALLOWED_KEY_LENGTHS = {
        16, 24, 32
    };

    /** The {@link SecureRandom} used to generate fresh IVs. */
    private final SecureRandom random = new SecureRandom();

    /** The AES key bound into this cipher instance. */
    private final SecretKeySpec key;

    /**
     * Creates a cipher bound to the given AES key.
     *
     * @param  keyBytes                 the raw AES key bytes (16,
     *                                  24, or 32 bytes)
     * @throws IllegalArgumentException if the key length is
     *                                  invalid
     */
    public AesGcmCipher(final byte[] keyBytes) {

        if (!isValidKeyLength(keyBytes.length)) {

            throw new IllegalArgumentException("AES key must be 16, 24, or 32 bytes; got " + keyBytes.length);
        }
        this.key = new SecretKeySpec(keyBytes.clone(), AES_ALGORITHM);
    }

    /**
     * Encrypts the given plaintext and returns an IV-prefixed
     * Base64 string suitable for storage in a single text column.
     *
     * <p>
     * Output layout: {@code base64(iv || ciphertext || tag)}.
     * </p>
     *
     * {@snippet :
     *
     * String stored = cipher.encrypt("PII".getBytes(StandardCharsets.UTF_8));
     * // stored is safe to persist in a plain TEXT column.
     * }
     *
     * @param  plaintext             the bytes to encrypt
     * @return                       the Base64-encoded IV + ciphertext
     * @throws IllegalStateException if the JDK rejects the GCM
     *                               transformation (should be
     *                               impossible — GCM is standard)
     */
    public String encrypt(final byte[] plaintext) {

        final byte[] iv = new byte[IV_LENGTH_BYTES];
        random.nextBytes(iv);

        final byte[] ciphertext = runCipher(Cipher.ENCRYPT_MODE, iv, plaintext);
        final byte[] combined = new byte[iv.length + ciphertext.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(ciphertext, 0, combined, iv.length, ciphertext.length);
        return Base64.getEncoder().encodeToString(combined);
    }

    /**
     * Decrypts an IV-prefixed Base64 string produced by
     * {@link #encrypt(byte[])}.
     *
     * {@snippet :
     *
     * byte[] plaintext = cipher.decrypt(storedValue);
     * }
     *
     * @param  encoded                  the Base64 IV + ciphertext
     * @return                          the decrypted plaintext bytes
     * @throws IllegalStateException    if the value is tampered with
     *                                  or was encrypted with a
     *                                  different key
     * @throws IllegalArgumentException if the input is too short
     *                                  to contain a valid IV
     */
    public byte[] decrypt(final String encoded) {

        final byte[] combined = Base64.getDecoder().decode(encoded);

        if (combined.length <= IV_LENGTH_BYTES) {

            throw new IllegalArgumentException(
                "Encrypted payload is too short: expected > " + IV_LENGTH_BYTES + " bytes");
        }

        final byte[] iv = new byte[IV_LENGTH_BYTES];
        System.arraycopy(combined, 0, iv, 0, IV_LENGTH_BYTES);
        final byte[] ciphertext = new byte[combined.length - IV_LENGTH_BYTES];
        System.arraycopy(combined, IV_LENGTH_BYTES, ciphertext, 0, ciphertext.length);
        return runCipher(Cipher.DECRYPT_MODE, iv, ciphertext);
    }

    private byte[] runCipher(final int mode, final byte[] iv, final byte[] input) {

        try {

            final Cipher cipher = Cipher.getInstance(AES_GCM_NO_PADDING);
            cipher.init(mode, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return cipher.doFinal(input);
        } catch (final GeneralSecurityException e) {

            throw new IllegalStateException("AES-GCM cipher operation failed", e);
        }
    }

    private static boolean isValidKeyLength(final int length) {

        for (final int allowed: ALLOWED_KEY_LENGTHS) {

            if (allowed == length) {

                return true;
            }
        }
        return false;
    }
}
