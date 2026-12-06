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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the JWT beans in {@link JwtSigningKeyConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JwtSigningKeyConfigTest {

    /** A 32-byte secret, the shortest HS256 accepts. */
    private static final String SECRET = "ultima-nexus-test-signing-secret";

    /** Lifetime of the round-trip token, in seconds. */
    private static final long TOKEN_LIFETIME_SECONDS = 60L;

    /** Subject claim asserted through the encode/decode round trip. */
    private static final String SUBJECT = "listener";

    /** Property literal setting the signing secret. */
    private static final String SECRET_PROPERTY = "ultima-nexus.security.filter-chain.jwt.signing-secret=" + SECRET;

    /**
     * The WebFlux type the Nimbus reactive decoder needs, named as a string
     * because WebFlux is deliberately not on this module's compile classpath.
     */
    private static final String WEB_CLIENT = "org.springframework.web.reactive.function.client.WebClient";

    /** The context runner over the JWT configuration under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(JwtSigningKeyConfig.class))
            .withUserConfiguration(PropertiesConfig.class);

    /**
     * A servlet application carrying the resource-server library but no WebFlux
     * gets no reactive decoder, rather than a context that fails to start.
     *
     * <p>
     * Measured on a running application: the interface ships in the
     * resource-server module while the Nimbus implementation reaches for
     * {@code WebClient}, so an interface-only condition matched and start-up
     * then died on {@code NoClassDefFoundError: WebClient} while merely
     * introspecting the returned type.
     * </p>
     */
    @Test
    void shouldNotRegisterReactiveDecoderWhenWebFluxIsAbsent() {

        runner.withPropertyValues(SECRET_PROPERTY)
            .withClassLoader(new FilteredClassLoader(WEB_CLIENT))
            .run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(JwtDecoder.class)
                .doesNotHaveBean(ReactiveJwtDecoder.class));
    }

    @Test
    void shouldNotRegisterJwtBeansWhenNoSigningSecretIsConfigured() {

        runner.run(context -> assertThat(context).hasNotFailed()
            .doesNotHaveBean(JwtEncoder.class)
            .doesNotHaveBean(JwtDecoder.class));
    }

    @Test
    void shouldRegisterMatchedEncoderAndDecoderWhenSigningSecretIsConfigured() {

        runner.withPropertyValues(SECRET_PROPERTY)
            .run(context -> assertThat(context).hasSingleBean(JwtEncoder.class).hasSingleBean(JwtDecoder.class));
    }

    @Test
    void shouldDecodeTokenTheEncoderSignedWhenBothComeFromTheSameSecret() {

        runner.withPropertyValues(SECRET_PROPERTY).run(context -> {

            final JwtEncoder encoder = context.getBean(JwtEncoder.class);
            final JwtDecoder decoder = context.getBean(JwtDecoder.class);
            final JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(SUBJECT)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(TOKEN_LIFETIME_SECONDS))
                .build();

            final String token
                = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                    .getTokenValue();
            final Jwt decoded = decoder.decode(token);

            assertThat(decoded.getSubject()).isEqualTo(SUBJECT);
        });
    }

    @Test
    void shouldFailWhenTheSigningSecretIsShorterThanHs256Requires() {

        runner.withPropertyValues("ultima-nexus.security.filter-chain.jwt.signing-secret=too-short")
            .run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining("at least 32 bytes"));
    }

    /** Enables the properties the JWT beans bind to. */
    @Configuration
    @EnableConfigurationProperties(SecurityFilterChainProperties.class)
    static class PropertiesConfig {

        // no-op
    }
}
