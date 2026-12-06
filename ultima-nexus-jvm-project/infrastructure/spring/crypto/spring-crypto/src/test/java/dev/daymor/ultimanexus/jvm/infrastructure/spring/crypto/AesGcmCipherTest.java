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

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AesGcmCipher} verifying the 2026 AES-GCM
 * invariants: fresh IV per call, authenticated decryption, key
 * length validation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AesGcmCipherTest {

    /** AES-128 key length in bytes. */
    private static final int AES_128_KEY_BYTES = 16;

    /** AES-192 key length in bytes. */
    private static final int AES_192_KEY_BYTES = 24;

    /** AES-256 key length in bytes. */
    private static final int AES_256_KEY_BYTES = 32;

    /** An invalid AES key length used to assert rejection. */
    private static final int INVALID_KEY_BYTES = 15;

    /** A fixed 256-bit AES key for deterministic tests. */
    private static final byte[] KEY_256 = new byte[AES_256_KEY_BYTES];

    /** A sample plaintext reused across tests. */
    private static final byte[] PLAINTEXT = "hello world".getBytes(StandardCharsets.UTF_8);

    @Test
    void shouldRoundTripPlaintext() {

        // Arrange
        final AesGcmCipher cipher = new AesGcmCipher(KEY_256);

        // Act
        final String encoded = cipher.encrypt(PLAINTEXT);
        final byte[] decrypted = cipher.decrypt(encoded);

        // Assert
        assertThat(decrypted).isEqualTo(PLAINTEXT);
    }

    @Test
    void shouldProduceDifferentCiphertextForSamePlaintextWhenIvIsRandom() {

        // Arrange — 2026 invariant: each encrypt must use a fresh IV;
        // ciphertexts for identical plaintext must therefore differ.
        final AesGcmCipher cipher = new AesGcmCipher(KEY_256);

        // Act
        final String first = cipher.encrypt(PLAINTEXT);
        final String second = cipher.encrypt(PLAINTEXT);

        // Assert
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldRejectTamperedCiphertext() {

        // Arrange
        final AesGcmCipher cipher = new AesGcmCipher(KEY_256);
        final String encoded = cipher.encrypt(PLAINTEXT);
        final byte[] decoded = Base64.getDecoder().decode(encoded);
        decoded[decoded.length - 1] ^= 0x01;
        final String tampered = Base64.getEncoder().encodeToString(decoded);

        // Act / Assert — GCM authentication tag catches the bit flip.
        assertThatThrownBy(() -> cipher.decrypt(tampered)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("cipher operation failed");
    }

    @Test
    void shouldRejectInvalidKeyLength() {

        assertThatThrownBy(() -> new AesGcmCipher(new byte[INVALID_KEY_BYTES]))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("AES key must be 16, 24, or 32 bytes");
    }

    @Test
    void shouldRejectShortEncryptedPayload() {

        // Arrange
        final AesGcmCipher cipher = new AesGcmCipher(KEY_256);
        final String tooShort = Base64.getEncoder().encodeToString(new byte[AesGcmCipher.IV_LENGTH_BYTES]);

        // Act / Assert
        assertThatThrownBy(() -> cipher.decrypt(tooShort)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("too short");
    }

    @Test
    void shouldAccept128And192And256BitKeys() {

        // 2026 guidance: all three AES-GCM key sizes are valid; most new deployments pick 256-bit.
        assertThat(new AesGcmCipher(new byte[AES_128_KEY_BYTES]).encrypt(PLAINTEXT)).isNotEmpty();
        assertThat(new AesGcmCipher(new byte[AES_192_KEY_BYTES]).encrypt(PLAINTEXT)).isNotEmpty();
        assertThat(new AesGcmCipher(new byte[AES_256_KEY_BYTES]).encrypt(PLAINTEXT)).isNotEmpty();
    }

    @Test
    void shouldRejectMalformedBase64Input() {

        // Arrange — characters outside the standard base64 alphabet
        // (e.g. '!', '@') force java.util.Base64 to throw before the
        // cipher ever sees the bytes. Confirms decode failures
        // surface as the JDK's own IllegalArgumentException with the
        // original cause, not as the cipher's generic
        // IllegalStateException — the distinction matters for
        // operators reading logs.
        final AesGcmCipher cipher = new AesGcmCipher(KEY_256);

        assertThatThrownBy(() -> cipher.decrypt("!!not-base64!!")).isInstanceOf(IllegalArgumentException.class);
    }
}
