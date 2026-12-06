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

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the three encrypted JPA
 * {@link jakarta.persistence.AttributeConverter} implementations,
 * verifying round-trip, null-handling, and the "no cipher
 * installed" failure mode.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EncryptedConvertersTest {

    /** AES-256 key length in bytes. */
    private static final int AES_256_KEY_BYTES = 32;

    /** A 256-bit AES key for deterministic tests. */
    private static final byte[] KEY_256 = new byte[AES_256_KEY_BYTES];

    @BeforeEach
    void installCipher() {

        CryptoKeyHolder.set(new AesGcmCipher(KEY_256));
    }

    @AfterEach
    void clearCipher() {

        CryptoKeyHolder.set(null);
    }

    @Test
    void shouldRoundTripString() {

        // Arrange
        final EncryptedStringConverter converter = new EncryptedStringConverter();
        final String original = "confidential";

        // Act
        final String encoded = converter.convertToDatabaseColumn(original);
        final String decoded = converter.convertToEntityAttribute(encoded);

        // Assert
        assertThat(decoded).isEqualTo(original);
        assertThat(encoded).isNotEqualTo(original);
    }

    @Test
    void shouldPassThroughNullString() {

        // Arrange
        final EncryptedStringConverter converter = new EncryptedStringConverter();

        // Act / Assert
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void shouldRoundTripUuid() {

        // Arrange
        final EncryptedUuidConverter converter = new EncryptedUuidConverter();
        final UUID original = UUID.randomUUID();

        // Act
        final String encoded = converter.convertToDatabaseColumn(original);
        final UUID decoded = converter.convertToEntityAttribute(encoded);

        // Assert
        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void shouldRoundTripInstantWithSubSecondPrecision() {

        // Arrange — sub-second precision must survive the round-trip.
        final EncryptedInstantConverter converter = new EncryptedInstantConverter();
        final Instant original = Instant.ofEpochSecond(1_700_000_000L, 123_456_789L);

        // Act
        final String encoded = converter.convertToDatabaseColumn(original);
        final Instant decoded = converter.convertToEntityAttribute(encoded);

        // Assert
        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void shouldFailFastWhenCipherIsNotInstalled() {

        // Arrange
        CryptoKeyHolder.set(null);
        final EncryptedStringConverter converter = new EncryptedStringConverter();

        // Act / Assert
        assertThatThrownBy(() -> converter.convertToDatabaseColumn("x")).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("No AesGcmCipher configured");
    }
}
