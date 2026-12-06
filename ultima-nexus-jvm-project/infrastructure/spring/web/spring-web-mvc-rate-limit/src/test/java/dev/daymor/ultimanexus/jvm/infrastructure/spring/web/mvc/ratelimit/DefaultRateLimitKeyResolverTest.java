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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit;

import java.security.Principal;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class DefaultRateLimitKeyResolverTest {

    /** API-key header the resolver is configured with. */
    private static final String API_KEY_HEADER = "X-API-Key";

    /** Tenant header the resolver is configured with. */
    private static final String TENANT_HEADER = "X-Tenant-ID";

    /** Standard forwarded-for header consulted for the client IP. */
    private static final String FORWARDED_FOR = "X-Forwarded-For";

    /** {@code USER} strategy name. */
    private static final String USER = "USER";

    /** {@code IP} strategy name. */
    private static final String IP = "IP";

    /** Client identifier used for the anonymous-fallback case. */
    private static final String ANON_CLIENT = "client-anon";

    /** Client identifier used for the direct (no proxy) case. */
    private static final String DIRECT_CLIENT = "client-direct";

    /** Client identifier used for the unknown-strategy fallback case. */
    private static final String FALLBACK_CLIENT = "client-fallback";

    /** Authenticated principal name fixture. */
    private static final String PRINCIPAL_NAME = "alice";

    /** API-key value fixture. */
    private static final String API_KEY_VALUE = "key-123";

    /** Tenant identifier fixture. */
    private static final String TENANT_VALUE = "tenant-9";

    /** Prefix the proxy address is built from, in a private range. */
    private static final String PROXY_PREFIX = "10.0.0.";

    /** Prefix the caller addresses are built from, in the RFC 5737 TEST-NET-2 range. */
    private static final String CALLER_PREFIX = "198.51.100.";

    /** Prefix the forged address is built from, in the RFC 5737 TEST-NET-3 range. */
    private static final String FORGED_PREFIX = "203.0.113.";

    /** The reverse proxy the resolver trusts. */
    private static final String TRUSTED_PROXY = PROXY_PREFIX + 1;

    /** A caller connecting directly, not through the proxy. */
    private static final String DIRECT_PEER = CALLER_PREFIX + 7;

    /** An address a caller forges at the left of the forwarded chain. */
    private static final String FORGED_HOP = FORGED_PREFIX + 66;

    /** The address the trusted proxy appended for the real caller. */
    private static final String REAL_CALLER = CALLER_PREFIX + 23;

    /** Mocked request the resolver inspects. */
    @Mock
    private HttpServletRequest request;

    /** The resolver under test. */
    private DefaultRateLimitKeyResolver resolver;

    @BeforeEach
    void setUp() {

        resolver = new DefaultRateLimitKeyResolver(API_KEY_HEADER, TENANT_HEADER,
            new ClientAddresses(List.of(TRUSTED_PROXY)));
    }

    @Test
    void shouldResolvePrincipalNameWhenUserStrategyAndAuthenticated() {

        final Principal principal = () -> PRINCIPAL_NAME;
        given(request.getUserPrincipal()).willReturn(principal);

        assertThat(resolver.resolve(request, USER)).isEqualTo(PRINCIPAL_NAME);
    }

    @Test
    void shouldFallBackToClientIpWhenUserStrategyAndAnonymous() {

        given(request.getUserPrincipal()).willReturn(null);
        given(request.getHeader(FORWARDED_FOR)).willReturn(null);
        given(request.getRemoteAddr()).willReturn(ANON_CLIENT);

        assertThat(resolver.resolve(request, USER)).isEqualTo(ANON_CLIENT);
    }

    @Test
    void shouldResolveApiKeyHeaderWhenApiKeyStrategy() {

        given(request.getHeader(API_KEY_HEADER)).willReturn(API_KEY_VALUE);

        assertThat(resolver.resolve(request, "API_KEY")).isEqualTo(API_KEY_VALUE);
    }

    @Test
    void shouldResolveTenantHeaderWhenTenantStrategy() {

        given(request.getHeader(TENANT_HEADER)).willReturn(TENANT_VALUE);

        assertThat(resolver.resolve(request, "TENANT")).isEqualTo(TENANT_VALUE);
    }

    @Test
    void shouldIgnoreForwardedHeaderWhenPeerIsNotTrustedProxy() {

        given(request.getHeader(FORWARDED_FOR)).willReturn(FORGED_HOP);
        given(request.getRemoteAddr()).willReturn(DIRECT_PEER);

        assertThat(resolver.resolve(request, IP)).isEqualTo(DIRECT_PEER);
    }

    @Test
    void shouldTakeRightmostUntrustedHopWhenPeerIsTrustedProxy() {

        given(request.getHeader(FORWARDED_FOR)).willReturn(FORGED_HOP + ", " + REAL_CALLER);
        given(request.getRemoteAddr()).willReturn(TRUSTED_PROXY);

        assertThat(resolver.resolve(request, IP)).isEqualTo(REAL_CALLER);
    }

    @Test
    void shouldUseRemoteAddressWhenIpStrategyAndNoForwardedHeader() {

        given(request.getHeader(FORWARDED_FOR)).willReturn(null);
        given(request.getRemoteAddr()).willReturn(DIRECT_CLIENT);

        assertThat(resolver.resolve(request, IP)).isEqualTo(DIRECT_CLIENT);
    }

    @Test
    void shouldFallBackToClientIpWhenStrategyUnknown() {

        given(request.getHeader(FORWARDED_FOR)).willReturn(null);
        given(request.getRemoteAddr()).willReturn(FALLBACK_CLIENT);

        assertThat(resolver.resolve(request, "WHATEVER")).isEqualTo(FALLBACK_CLIENT);
    }
}
