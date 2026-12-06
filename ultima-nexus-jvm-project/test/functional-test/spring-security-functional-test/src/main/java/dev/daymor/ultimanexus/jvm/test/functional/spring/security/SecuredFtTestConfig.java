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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

/**
 * Turnkey test configuration that supplies the authentication side
 * for functional tests of {@code @Secured} endpoints.
 *
 * <p>
 * The framework's opt-in {@code SecurityFilterChain} authorises
 * requests but deliberately leaves authentication to the
 * application. This configuration fills that gap for tests: it
 * registers an HMAC {@link JwtDecoder} that verifies tokens minted by
 * the paired {@link JwtTestFactory} (same shared secret), and exposes
 * the factory as a bean so a test can mint role-bearing tokens. The
 * framework chain then wires {@code oauth2ResourceServer().jwt()}
 * automatically because a {@code JwtDecoder} bean is present, mapping
 * the token's {@code roles} claim to {@code ROLE_*} authorities.
 * </p>
 *
 * <p>
 * Import this alongside the database container config and enable the
 * filter chain via a property on the test class:
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import({
 *     PostgresContainerTestConfig.class, SecuredFtTestConfig.class
 * })
 * @TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
 * class AuthorFT implements FTSecuredAccessTest {
 *     // template methods supplied by the generator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JwtTestFactory
 * @since  0.9.0
 */
@TestConfiguration
public class SecuredFtTestConfig {

    /**
     * Shared HMAC secret signing and verifying test tokens. At least
     * 256 bits (32 bytes) as HS256 requires.
     *
     * <p>
     * Hard-coded by design: a functional-test fixture must sign and
     * verify with the same known secret, and no production key ever
     * touches this module. The hard-coded-crypto-key analyser warning
     * is therefore not applicable here.
     * </p>
     */
    @SuppressWarnings("PMD.HardCodedCryptoKey")
    public static final String TEST_SECRET = "ultima-nexus-functional-test-hmac-secret-key-256bit!";

    /** Key algorithm matching the HS256 signer in {@link JwtTestFactory}. */
    private static final String HMAC_SHA256 = "HmacSHA256";

    /**
     * Registers the {@link JwtTestFactory} that mints role-bearing
     * test tokens.
     *
     * @return The token factory.
     */
    @Bean
    public JwtTestFactory jwtTestFactory() {

        return new JwtTestFactory(TEST_SECRET);
    }

    /**
     * Registers an HMAC {@link JwtDecoder} verifying tokens signed
     * with {@link #TEST_SECRET}. Its presence triggers the framework
     * filter chain's JWT resource-server wiring.
     *
     * <p>
     * Registered on every application type, as the framework's own
     * signing-key configuration registers it: a WebFlux application's
     * HTTP chain verifies with the reactive peer below, but its gRPC
     * server authenticates each call through this blocking decoder, so
     * withholding it there would leave every gRPC call unauthenticated.
     * </p>
     *
     * @return The HMAC JWT decoder.
     */
    @Bean
    public JwtDecoder jwtDecoder() {

        return NimbusJwtDecoder.withSecretKey(secretKey()).build();
    }

    /**
     * Registers the reactive peer of {@link #jwtDecoder()}, verifying the
     * same tokens on a WebFlux application.
     *
     * <p>
     * A reactive resource server resolves a {@code ReactiveJwtDecoder} and
     * never the servlet one, so without this bean a WebFlux application
     * validates no token and answers every secured request {@code 401} —
     * even though a decoder is present and the chain is installed.
     * </p>
     *
     * @return The reactive HMAC JWT decoder.
     */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    public ReactiveJwtDecoder reactiveJwtDecoder() {

        return NimbusReactiveJwtDecoder.withSecretKey(secretKey()).build();
    }

    private static SecretKeySpec secretKey() {

        return new SecretKeySpec(TEST_SECRET.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
    }
}
