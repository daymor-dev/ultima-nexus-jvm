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
 * Unit tests for {@link FederatedRedirectPolicy}: the RFC 8252 redirect rules,
 * including the near misses an attacker would try.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedRedirectPolicyTest {

    /** A claimed {@code https} redirect, such as an App Link or a Universal Link. */
    private static final String CLAIMED_REDIRECT = "https://app.example.com/callback";

    /** The policy over the desktop and mobile clients. */
    private final FederatedRedirectPolicy policy = new FederatedRedirectPolicy(FederatedBrokerFixtures.properties());

    @Test
    void shouldAllowLoopbackRedirectOnAnyPort() {

        assertThat(policy.allows(FederatedBrokerFixtures.DESKTOP, FederatedBrokerFixtures.LOOPBACK_REDIRECT)).isTrue();
    }

    @Test
    void shouldRefuseLoopbackRedirectOnOtherPath() {

        assertThat(policy.allows(FederatedBrokerFixtures.DESKTOP, "http://127.0.0.1:53817/elsewhere")).isFalse();
    }

    @Test
    void shouldRefuseLocalhostForLoopbackRegistration() {

        assertThat(policy.allows(FederatedBrokerFixtures.DESKTOP, "http://localhost:53817/callback")).isFalse();
    }

    @Test
    void shouldRefuseRedirectCarryingFragment() {

        assertThat(policy.allows(FederatedBrokerFixtures.DESKTOP, "http://127.0.0.1:53817/callback#x")).isFalse();
    }

    @Test
    void shouldAllowExactAppSchemeRedirect() {

        assertThat(policy.allows(FederatedBrokerFixtures.MOBILE, FederatedBrokerFixtures.APP_REDIRECT)).isTrue();
    }

    @Test
    void shouldRefuseAppSchemeRedirectWithExtraPath() {

        assertThat(policy.allows(FederatedBrokerFixtures.MOBILE, FederatedBrokerFixtures.APP_REDIRECT + "/x"))
            .isFalse();
    }

    @Test
    void shouldRefuseRedirectRegisteredForAnotherClient() {

        assertThat(policy.allows(FederatedBrokerFixtures.MOBILE, FederatedBrokerFixtures.LOOPBACK_REDIRECT)).isFalse();
    }

    @Test
    void shouldRefuseUnknownClient() {

        assertThat(policy.allows("unknown", FederatedBrokerFixtures.APP_REDIRECT)).isFalse();
    }

    @Test
    void shouldFailStartupWhenNoClientIsRegistered() {

        final FederatedBrokerProperties none = new FederatedBrokerProperties(FederatedBrokerFixtures.CODE_LIFETIME,
            FederatedBrokerFixtures.CODE_LIFETIME, Map.of(), null);

        assertThatThrownBy(() -> new FederatedRedirectPolicy(none)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("no client is registered");
    }

    @Test
    void shouldFailStartupWhenLoopbackIsNamedLocalhost() {

        assertThatThrownBy(() -> policyRegistering("http://localhost/callback"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("§8.3");
    }

    @Test
    void shouldFailStartupWhenPlainHttpLeavesLoopback() {

        assertThatThrownBy(() -> policyRegistering("http://app.example.com/callback"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("loopback");
    }

    @Test
    void shouldFailStartupWhenLoopbackFixesPort() {

        assertThatThrownBy(() -> policyRegistering("http://127.0.0.1:8080/callback"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("without a port");
    }

    @Test
    void shouldFailStartupWhenPrivateSchemeIsNotReverseDomain() {

        assertThatThrownBy(() -> policyRegistering("notes:/callback")).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("§7.1");
    }

    @Test
    void shouldAcceptClaimedHttpsRegistration() {

        final FederatedRedirectPolicy claimed = policyRegistering(CLAIMED_REDIRECT);

        assertThat(claimed.allows(FederatedBrokerFixtures.MOBILE, CLAIMED_REDIRECT)).isTrue();
    }

    /**
     * A policy whose mobile client registers one redirect URI.
     *
     * @param  redirectUri The registered URI.
     * @return             The policy.
     */
    private static FederatedRedirectPolicy policyRegistering(final String redirectUri) {

        final Map<String, FederatedBrokerProperties.Client> clients
            = Map.of(FederatedBrokerFixtures.MOBILE, new FederatedBrokerProperties.Client(List.of(redirectUri), null));

        return new FederatedRedirectPolicy(new FederatedBrokerProperties(FederatedBrokerFixtures.CODE_LIFETIME,
            FederatedBrokerFixtures.CODE_LIFETIME, clients, null));
    }
}
