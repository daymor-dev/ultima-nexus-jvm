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

import java.util.Base64;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link CryptoAutoConfiguration} verifying
 * that a Base64-encoded AES key sourced from the Spring environment
 * is installed into {@link CryptoKeyHolder} at application
 * startup, and that the round-trip converter path works through
 * the real Spring context.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringJUnitConfig(CryptoAutoConfiguration.class)
class CryptoAutoConfigurationIT {

    /** AES-256 key length in bytes. */
    private static final int AES_256_KEY_BYTES = 32;

    /** A sample plaintext used to verify the round-trip. */
    private static final String SECRET = "secret";

    /** A fixed 256-bit AES key, Base64-encoded — test-only. */
    private static final String BASE64_KEY = Base64.getEncoder().encodeToString(new byte[AES_256_KEY_BYTES]);

    static {

        System.setProperty(CryptoAutoConfiguration.KEY_PROPERTY, BASE64_KEY);
    }

    /** The Spring-injected cipher bean. */
    @Autowired
    private AesGcmCipher cipher;

    /**
     * Cleans up the shared static state once all tests in the
     * class have finished — the Spring ApplicationContext is
     * cached across tests, so per-test teardown would defeat the
     * cipher installation done by {@link CryptoAutoConfiguration}
     * on context creation.
     */
    @AfterAll
    static void cleanup() {

        CryptoKeyHolder.set(null);
        System.clearProperty(CryptoAutoConfiguration.KEY_PROPERTY);
    }

    @Test
    void shouldInstallCipherFromEnvironmentPropertyOnStartup() {

        // Arrange / Act — Spring wires the config from the system property set above.

        // Assert
        assertThat(cipher).isNotNull();
        assertThat(CryptoKeyHolder.get()).isSameAs(cipher);
    }

    @Test
    void shouldEncryptAndDecryptThroughTheConvertedBean() {

        // Arrange
        final EncryptedStringConverter converter = new EncryptedStringConverter();

        // Act
        final String encoded = converter.convertToDatabaseColumn(SECRET);
        final String decoded = converter.convertToEntityAttribute(encoded);

        // Assert
        assertThat(decoded).isEqualTo(SECRET);
    }
}
