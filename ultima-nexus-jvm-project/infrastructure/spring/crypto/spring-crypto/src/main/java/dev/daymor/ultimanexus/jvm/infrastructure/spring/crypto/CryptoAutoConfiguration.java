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

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Installs an {@link AesGcmCipher} into {@link CryptoKeyHolder} on
 * application startup from the {@code ultima-nexus.crypto.key}
 * property.
 *
 * <p>
 * The key must be supplied as a Base64-encoded 16-, 24-, or
 * 32-byte value — Base64 is the lingua franca of secret stores
 * (Vault, AWS Secrets Manager, Kubernetes Secrets, etc.), so
 * callers can pipe the raw value through without reshaping. Source
 * the value from the Spring environment — <strong>never hardcode
 * it</strong>.
 * </p>
 *
 * {@snippet :
 * # application.yml
 * ultima-nexus:
 *   crypto:
 *     key: ${CRYPTO_KEY}  # Base64(32-byte AES-256 key)
 * }
 *
 * <p>
 * When the property is absent or empty, the configuration is a
 * no-op: no cipher is installed. This keeps the module opt-in —
 * applications that don't use field-level encryption get no extra
 * startup burden. Downstream converters throw on first use if
 * anyone references them without the property being set.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
public class CryptoAutoConfiguration {

    /** The Spring property that carries the Base64-encoded AES key. */
    public static final String KEY_PROPERTY = "ultima-nexus.crypto.key";

    /**
     * Spring-injected constructor: reads the Base64-encoded AES key
     * from the environment and installs the cipher into
     * {@link CryptoKeyHolder} immediately. Running the install
     * here (rather than through {@code @PostConstruct} or
     * {@code InitializingBean.afterPropertiesSet}) keeps the whole
     * initialisation story in one place and executes well before
     * Spring Data JPA's {@code EntityManagerFactory} is built,
     * which is the only ordering constraint the holder has.
     *
     * @param base64Key the Base64-encoded key, or {@code null}
     *                  when the property is unset (module stays a
     *                  no-op until a key is provided)
     */
    public CryptoAutoConfiguration(@Value("${" + KEY_PROPERTY + ":}") final @Nullable String base64Key) {

        if (base64Key == null || base64Key.isEmpty()) {

            return;
        }
        final byte[] keyBytes = Base64.getDecoder().decode(base64Key);
        CryptoKeyHolder.set(new AesGcmCipher(keyBytes));
    }

    /**
     * Exposes the installed cipher as a Spring bean so that
     * application code can inject it directly if needed (for
     * example, for service-layer encryption outside the JPA
     * converter path).
     *
     * @return                       the cipher, never {@code null}
     * @throws IllegalStateException if no key was configured
     */
    @Bean
    public AesGcmCipher aesGcmCipher() {

        return CryptoKeyHolder.require();
    }
}
