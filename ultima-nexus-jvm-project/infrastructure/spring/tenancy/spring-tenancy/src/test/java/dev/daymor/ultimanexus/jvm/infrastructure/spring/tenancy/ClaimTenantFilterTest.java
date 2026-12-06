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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TokenTenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Unit test proving the claim tenant filter binds the tenant of the authenticated caller's token, never one a
 * header names, refuses a caller whose token names none or whose header disagrees with it, and clears the binding
 * afterwards.
 *
 * @author Malcolm Rozé
 */
@ExtendWith(MockitoExtension.class)
class ClaimTenantFilterTest {

    /** Tenant header name. */
    private static final String HEADER = "X-Tenant-Id";

    /** Tenant claim name. */
    private static final String CLAIM = "tenant_id";

    /** The token's tenant. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** The forbidden status. */
    private static final int FORBIDDEN = 403;

    /** The status of a request the filter let through. */
    private static final int OK = 200;

    /** The caller's name. */
    private static final String ALICE = "alice";

    /** Mock security accessor supplying the principal's claims. */
    @Mock
    private SecurityContextAccessor securityContextAccessor;

    /** Real per-thread tenant holder. */
    private final ThreadLocalTenantContext tenantContext = new ThreadLocalTenantContext();

    /** Capturing logging context. */
    private final RecordingLoggingContext loggingContext = new RecordingLoggingContext();

    /** The inbound request. */
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    /** The reply. */
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void shouldBindTokenTenantDuringChainAndClearAfterwards() throws ServletException, IOException {

        authenticate(Map.of(CLAIM, ACME));
        final FilterChain chain = (req, res) -> {

            assertThat(tenantContext.getCurrentTenant()).contains(ACME);
            assertThat(loggingContext.get(CorrelationKeys.TENANT_ID)).isEqualTo(ACME);
        };

        filter().doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(OK);
        assertThat(tenantContext.getCurrentTenant()).isEmpty();
        assertThat(loggingContext.get(CorrelationKeys.TENANT_ID)).isNull();
    }

    @Test
    void shouldIgnoreHeaderWhenNobodyIsAuthenticated() throws ServletException, IOException {

        given(securityContextAccessor.currentPrincipal()).willReturn(Optional.empty());
        request.addHeader(HEADER, GLOBEX);
        final AtomicBoolean ran = new AtomicBoolean();

        filter().doFilter(request, response, (req, res) -> {

            ran.set(true);
            assertThat(tenantContext.getCurrentTenant()).isEmpty();
        });

        assertThat(ran).isTrue();
    }

    @Test
    void shouldRefuseCallerWhoseTokenNamesNoTenant() throws ServletException, IOException {

        authenticate(Map.of("sub", ALICE));
        request.addHeader(HEADER, ACME);
        final AtomicBoolean ran = new AtomicBoolean();

        filter().doFilter(request, response, (req, res) -> ran.set(true));

        assertThat(ran).isFalse();
        assertThat(response.getStatus()).isEqualTo(FORBIDDEN);
        assertThat(response.getContentType()).isEqualTo(TokenTenant.Refused.MEDIA_TYPE);
        assertThat(response.getContentAsString()).contains(TokenTenant.TENANT_CLAIM_REQUIRED);
    }

    @Test
    void shouldRefuseHeaderThatDisagreesWithToken() throws ServletException, IOException {

        authenticate(Map.of(CLAIM, ACME));
        request.addHeader(HEADER, GLOBEX);
        final AtomicBoolean ran = new AtomicBoolean();

        filter().doFilter(request, response, (req, res) -> ran.set(true));

        assertThat(ran).isFalse();
        assertThat(response.getStatus()).isEqualTo(FORBIDDEN);
        assertThat(response.getContentAsString()).contains(TokenTenant.TENANT_MISMATCH);
        assertThat(tenantContext.getCurrentTenant()).isEmpty();
    }

    @Test
    void shouldVaryReplyOnTenantHeader() throws ServletException, IOException {

        authenticate(Map.of(CLAIM, ACME));

        filter().doFilter(request, response, (req, res) -> {

            // The chain only has to run; the reply headers are set before it.
        });

        assertThat(response.getHeaders("Vary")).contains(HEADER);
    }

    private void authenticate(final Map<String, Object> claims) {

        given(securityContextAccessor.currentPrincipal())
            .willReturn(Optional.of(new Principal("u1", ALICE, Set.of(), claims)));
    }

    private ClaimTenantFilter filter() {

        return new ClaimTenantFilter(tenantContext, loggingContext, securityContextAccessor, CLAIM, HEADER);
    }
}
