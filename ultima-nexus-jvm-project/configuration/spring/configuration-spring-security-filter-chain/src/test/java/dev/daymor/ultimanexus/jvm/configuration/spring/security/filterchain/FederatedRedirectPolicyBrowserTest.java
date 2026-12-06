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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FederatedRedirectPolicy} on a browser client: RFC 9700 exact matching, with plain
 * {@code http} accepted only on {@code localhost} or a loopback address.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedRedirectPolicyBrowserTest {

    /** The browser client's id. */
    private static final String WEB = "web";

    /** A single-page app's development redirect. */
    private static final String DEVELOPMENT_REDIRECT = "http://localhost:8081/oauth2-callback.html";

    /** A single-page app's production redirect. */
    private static final String PRODUCTION_REDIRECT = "https://app.example.com/oauth2-callback.html";

    /** A development redirect naming the loopback interface by address. */
    private static final String LOOPBACK_REDIRECT = "http://127.0.0.1:8081/cb";

    /** The policy over one browser client registering both. */
    private final FederatedRedirectPolicy policy = browserRegistering(DEVELOPMENT_REDIRECT, PRODUCTION_REDIRECT);

    @Test
    void shouldAllowExactLocalhostRedirectForDevelopment() {

        assertThat(policy.allows(WEB, DEVELOPMENT_REDIRECT)).isTrue();
    }

    @Test
    void shouldRefuseLocalhostRedirectOnAnotherPort() {

        assertThat(policy.allows(WEB, "http://localhost:9999/oauth2-callback.html")).isFalse();
    }

    @Test
    void shouldAllowExactHttpsRedirect() {

        assertThat(policy.allows(WEB, PRODUCTION_REDIRECT)).isTrue();
    }

    @Test
    void shouldRefuseHttpsRedirectWithExtraQuery() {

        assertThat(policy.allows(WEB, PRODUCTION_REDIRECT + "?next=/")).isFalse();
    }

    @Test
    void shouldAcceptLoopbackAddressWithPortForDevelopment() {

        final FederatedRedirectPolicy loopback = browserRegistering(LOOPBACK_REDIRECT);

        assertThat(loopback.allows(WEB, LOOPBACK_REDIRECT)).isTrue();
    }

    @Test
    void shouldFailStartupWhenPlainHttpLeavesLocalhost() {

        assertThatThrownBy(() -> browserRegistering("http://app.example.com/cb"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("RFC 9700");
    }

    @Test
    void shouldFailStartupWhenBrowserRegistersPrivateScheme() {

        assertThatThrownBy(() -> browserRegistering("com.example.app:/cb")).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("browser client");
    }

    private static FederatedRedirectPolicy browserRegistering(final String... redirectUris) {

        final Map<String, FederatedBrokerProperties.Client> clients = Map.of(WEB,
            new FederatedBrokerProperties.Client(List.of(redirectUris), FederatedBrokerProperties.ClientKind.BROWSER));

        return new FederatedRedirectPolicy(new FederatedBrokerProperties(FederatedBrokerFixtures.CODE_LIFETIME,
            FederatedBrokerFixtures.CODE_LIFETIME, clients, null));
    }
}
