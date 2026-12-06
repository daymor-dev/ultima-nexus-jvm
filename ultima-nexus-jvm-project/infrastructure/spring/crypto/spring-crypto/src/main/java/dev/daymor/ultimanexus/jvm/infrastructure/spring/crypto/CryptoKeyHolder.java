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

import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;

/**
 * Static bridge between the Spring-managed cipher configuration
 * and JPA-instantiated {@link jakarta.persistence.AttributeConverter}
 * implementations.
 *
 * <p>
 * JPA creates converters reflectively via a no-arg constructor and
 * does not wire them through the Spring container, which means
 * Spring injection (field, constructor, or setter) is unavailable
 * inside a converter. The idiomatic 2026 workaround is a static
 * holder populated by a Spring {@code @Configuration} bean at
 * startup: the converter reads the cipher from the holder on each
 * {@code convertToDatabaseColumn} / {@code convertToEntityAttribute}
 * call.
 * </p>
 *
 * {@snippet :
 * // At application startup (Spring @Configuration):
 * byte[] key = Base64.getDecoder().decode(env.getProperty("ultima-nexus.crypto.key"));
 * CryptoKeyHolder.set(new AesGcmCipher(key));
 *
 * // From the JPA-managed converter:
 * String encoded = CryptoKeyHolder.require().encrypt(plaintext);
 * }
 *
 * <p>
 * Callers should never instantiate this class — all access is
 * through the {@code static} methods. The holder is thread-safe:
 * the backing reference is an {@link AtomicReference} so writes
 * from the Spring container thread are visible to any JPA thread
 * without further synchronisation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CryptoKeyHolder {

    /** The shared cipher reference with cross-thread visibility. */
    private static final AtomicReference<@Nullable AesGcmCipher> CIPHER = new AtomicReference<>();

    private CryptoKeyHolder() {}

    /**
     * Installs the cipher instance. Called by the framework's
     * auto-configuration on application startup; callers may also
     * install a custom cipher for testing or for key-rotation
     * scenarios.
     *
     * @param instance the cipher to install (may be {@code null}
     *                 to clear it, typically only in tests)
     */
    public static void set(final @Nullable AesGcmCipher instance) {

        CIPHER.set(instance);
    }

    /**
     * Returns the installed cipher, or {@code null} if none has
     * been configured.
     *
     * @return the cipher, or {@code null}
     */
    @Nullable
    public static AesGcmCipher get() {

        return CIPHER.get();
    }

    /**
     * Returns the installed cipher, or throws if none has been
     * configured.
     *
     * {@snippet :
     *
     * String encoded = CryptoKeyHolder.require().encrypt(plaintext);
     * }
     *
     * @return                       the configured cipher
     * @throws IllegalStateException if no cipher has been installed
     */
    public static AesGcmCipher require() {

        final AesGcmCipher current = CIPHER.get();

        if (current == null) {

            throw new IllegalStateException(
                "No AesGcmCipher configured. Install one via CryptoKeyHolder.set(...) at application startup.");
        }
        return current;
    }
}
