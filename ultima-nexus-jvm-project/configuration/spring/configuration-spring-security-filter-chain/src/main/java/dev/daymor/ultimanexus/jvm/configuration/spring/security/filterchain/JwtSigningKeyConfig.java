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

import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import dev.daymor.ultimanexus.jvm.application.contract.security.TokenClaimCheck;

/**
 * Registers a matched HS256 {@link JwtEncoder} / {@link JwtDecoder} pair
 * from a configured shared secret.
 *
 * <p>
 * Deliberately stack-neutral: a self-hosted application that signs its own
 * tokens needs the same key material whether it runs on the servlet stack
 * or on WebFlux, and both {@code NimbusJwtEncoder} and
 * {@code NimbusJwtDecoder} are plain JOSE types with no web dependency. It
 * therefore registers independently of either filter-chain
 * auto-configuration, rather than riding along with the servlet one.
 * </p>
 *
 * <p>
 * Both beans are registered only when
 * {@code ultima-nexus.security.filter-chain.jwt.signing-secret} is set. The
 * framework never invents a key: one generated at startup would invalidate
 * every issued token on restart and differ between instances, a failure
 * that appears only in production.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.security.filter-chain.jwt.signing-secret = <at least 32 bytes>
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityFilterChainProperties
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(SecurityFilterChainProperties.class)
@ConditionalOnClass(JwtDecoder.class)
@ConditionalOnProperty(prefix = "ultima-nexus.security.filter-chain.jwt", name = "signing-secret")
public class JwtSigningKeyConfig {

    /** JCA name of the HMAC key algorithm backing HS256. */
    private static final String HMAC_SHA256 = "HmacSHA256";

    /** Shortest secret HS256 accepts: the HMAC block size, in bytes. */
    private static final int MINIMUM_SECRET_BYTES = 32;

    /**
     * Registers a {@link JwtDecoder} over the configured shared secret.
     *
     * @param  properties  The bound configuration properties.
     * @param  claimChecks The application's contributed claim checks, applied in
     *                     addition to the standard signature and expiry checks.
     * @return             The HS256 decoder over the configured secret.
     */
    @Bean
    @ConditionalOnMissingBean
    public JwtDecoder ultimaNexusJwtDecoder(
        final SecurityFilterChainProperties properties, final ObjectProvider<TokenClaimCheck> claimChecks) {

        final NimbusJwtDecoder decoder
            = NimbusJwtDecoder.withSecretKey(signingKey(properties)).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(validatorFor(claimChecks));

        return decoder;
    }

    /**
     * Registers the reactive peer of {@link #ultimaNexusJwtDecoder}, so a
     * WebFlux application verifies the same tokens it issues.
     *
     * <p>
     * A reactive resource server resolves a {@link ReactiveJwtDecoder} and
     * never the servlet {@code JwtDecoder}, so without this bean a WebFlux
     * application signs a token with the configured secret and then rejects
     * it unread — answering {@code 401} to a token it just minted.
     * </p>
     *
     * <p>
     * Guarded on {@code WebClient} and not merely on {@link ReactiveJwtDecoder}:
     * the interface ships in the resource-server module, while the Nimbus
     * implementation of it reaches for WebFlux. A servlet application that adds
     * the resource-server library therefore satisfies an interface-only
     * condition and then fails to start, on a
     * {@code NoClassDefFoundError: WebClient} raised while merely introspecting
     * the returned type — a failure that names neither this bean's purpose nor
     * the missing dependency. Naming the implementation's own requirement makes
     * the bean simply absent instead, which is correct for a servlet stack.
     * </p>
     *
     * @param  properties  The bound configuration properties.
     * @param  claimChecks The application's contributed claim checks, applied in
     *                     addition to the standard signature and expiry checks.
     * @return             The reactive HS256 decoder over the configured secret.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnClass(name = {
        "org.springframework.security.oauth2.jwt.ReactiveJwtDecoder",
        "org.springframework.web.reactive.function.client.WebClient"
    })
    public ReactiveJwtDecoder ultimaNexusReactiveJwtDecoder(
        final SecurityFilterChainProperties properties, final ObjectProvider<TokenClaimCheck> claimChecks) {

        final NimbusReactiveJwtDecoder decoder
            = NimbusReactiveJwtDecoder.withSecretKey(signingKey(properties)).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(validatorFor(claimChecks));

        return decoder;
    }

    /**
     * The validator the decoder applies: the standard checks, plus whatever the
     * application contributed.
     *
     * <p>
     * Composed here rather than left to the application, because a check declared
     * and not consulted is the exact failure the checks exist to prevent one level
     * up — a version claim written into every token and compared by nothing revokes
     * nothing. And an application that replaced the decoder to add one would have to
     * re-derive the signing key, the algorithm and the standard validators, where
     * getting any of them subtly wrong is a security regression with no symptom.
     * </p>
     *
     * @param  claimChecks The application's contributed checks.
     * @return             The composed validator.
     */
    private static OAuth2TokenValidator<Jwt> validatorFor(final ObjectProvider<TokenClaimCheck> claimChecks) {

        final List<TokenClaimCheck> checks = claimChecks.orderedStream().toList();
        final OAuth2TokenValidator<Jwt> standard = JwtValidators.createDefault();

        if (checks.isEmpty()) {

            return standard;
        }
        return new DelegatingOAuth2TokenValidator<>(standard, new ClaimCheckValidator(checks));
    }

    /**
     * Registers the matching {@link JwtEncoder} for the configured signing
     * secret, so an application that issues its own tokens does not
     * hand-wire JOSE types.
     *
     * @param  properties The bound configuration properties.
     * @return            The HS256 encoder over the configured secret.
     */
    @Bean
    @ConditionalOnMissingBean
    public JwtEncoder ultimaNexusJwtEncoder(final SecurityFilterChainProperties properties) {

        return new NimbusJwtEncoder(new ImmutableSecret<>(signingKey(properties)));
    }

    private static SecretKey signingKey(final SecurityFilterChainProperties properties) {

        final String secret = properties.jwt().signingSecret();

        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MINIMUM_SECRET_BYTES) {

            throw new IllegalStateException("'ultima-nexus.security.filter-chain.jwt.signing-secret' must be at least "
                + MINIMUM_SECRET_BYTES
                + " bytes for HS256; a shorter key is rejected by the JOSE specification.");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
    }
}
