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

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCookie;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JwtFederatedBrokerHook}: the token it issues is one
 * the chain's own decoder accepts, naming the account and carrying its roles.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JwtFederatedBrokerHookTest {

    /** The claim roles travel in. */
    private static final String ROLES_CLAIM = SecurityFilterChainProperties.DEFAULT_ROLES_CLAIM;

    /** The token's lifetime. */
    private static final Duration LIFETIME = Duration.ofMinutes(15);

    /** The cookie the chain reads a bearer token from. */
    private static final String COOKIE = "access_token";

    /** The linked account, whose admin role a linker returned already prefixed. */
    private static final Principal ACCOUNT = new Principal(FederatedLoginFixtures.ACCOUNT_ID,
        FederatedLoginFixtures.ACCOUNT_NAME, Set.of("ROLE_ADMIN"), Map.of());

    /** The context runner over the chain's signing key. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(JwtSigningKeyConfig.class))
            .withUserConfiguration(PropertiesConfig.class)
            .withPropertyValues(
                "ultima-nexus.security.filter-chain.jwt.signing-secret=broker-test-signing-secret-value-32");

    @Test
    void shouldNameLinkedAccountAsSubject() {

        runner.run(context -> assertThat(issued(context).getSubject()).isEqualTo(FederatedLoginFixtures.ACCOUNT_ID));
    }

    @Test
    void shouldCarryRolesWithoutAuthorityPrefix() {

        runner.run(context -> assertThat(issued(context).getClaimAsStringList(ROLES_CLAIM)).containsExactly("ADMIN"));
    }

    @Test
    void shouldAddressTokenToRedeemingClient() {

        runner
            .run(context -> assertThat(issued(context).getAudience()).containsExactly(FederatedBrokerFixtures.DESKTOP));
    }

    @Test
    void shouldSetTheChainsBearerTokenCookieForBrowserClient() {

        runner.run(context -> {

            final FederatedCredential credential = credential(context, COOKIE, Set.of(FederatedBrokerFixtures.DESKTOP));

            assertThat(credential.cookies()).singleElement().satisfies(cookie -> {

                assertThat(cookie.name()).isEqualTo(COOKIE);
                assertThat(cookie.value()).isEqualTo(credential.accessToken());
                assertThat(cookie.maxAge()).isEqualTo(LIFETIME);
                assertThat(cookie.httpOnly()).isTrue();
                assertThat(cookie.sameSite()).isEqualTo(FederatedCookie.SameSite.STRICT);
            });
        });
    }

    @Test
    void shouldSetNoCookieForNativeClient() {

        runner.run(context -> assertThat(credential(context, COOKIE, Set.of()).cookies()).isEmpty());
    }

    @Test
    void shouldSetNoCookieWhenTheChainReadsNone() {

        runner.run(context -> assertThat(credential(context, null, Set.of(FederatedBrokerFixtures.DESKTOP)).cookies())
            .isEmpty());
    }

    /**
     * Issues a token through the hook and decodes it with the chain's decoder.
     *
     * @param  context The running context.
     * @return         The decoded token.
     */
    private static Jwt issued(final ApplicationContext context) {

        return context.getBean(JwtDecoder.class).decode(credential(context, null, Set.of()).accessToken());
    }

    /**
     * Issues a credential through the hook for the desktop client.
     *
     * @param  context  The running context.
     * @param  cookie   The chain's bearer-token cookie, or {@code null}.
     * @param  browsers The browser-based client ids.
     * @return          The credential.
     */
    private static FederatedCredential credential(
        final ApplicationContext context, final @Nullable String cookie, final Set<String> browsers) {

        final JwtFederatedBrokerHook hook = new JwtFederatedBrokerHook(context.getBean(JwtEncoder.class), ROLES_CLAIM,
            LIFETIME, Clock.systemUTC(), cookie, browsers);

        return hook.complete(LinkedAccount.of(ACCOUNT), FederatedBrokerFixtures.desktopRequest()
            .handoffFor(FederatedBrokerFixtures.IDENTITY, FederatedBrokerFixtures.NOW));
    }

    /** Binds the chain's properties, as the chain's own configuration does. */
    @Configuration
    @EnableConfigurationProperties(SecurityFilterChainProperties.class)
    static class PropertiesConfig {

        // Only its annotations are read
    }
}
