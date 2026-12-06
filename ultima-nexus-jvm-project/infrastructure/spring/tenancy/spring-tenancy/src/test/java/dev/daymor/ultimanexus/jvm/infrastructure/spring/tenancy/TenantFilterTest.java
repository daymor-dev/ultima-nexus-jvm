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
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit test proving the tenant filter resolves the tenant from the
 * header, binds it onto the tenant context and the logging MDC for the
 * duration of the chain, and clears both afterwards.
 *
 * @author Malcolm Rozé
 */
@ExtendWith(MockitoExtension.class)
class TenantFilterTest {

    /** Tenant header name. */
    private static final String HEADER = "X-Tenant-Id";

    /** The response header naming the request headers a reply depends on. */
    private static final String VARY = "Vary";

    /** The host header a sub-domain resolver reads. */
    private static final String HOST = "Host";

    /** Sample tenant identifier. */
    private static final String TENANT = "acme";

    /** Mock inbound request. */
    @Mock
    private HttpServletRequest request;

    /** Mock response. */
    @Mock
    private HttpServletResponse response;

    /** Real per-thread tenant holder. */
    private final ThreadLocalTenantContext tenantContext = new ThreadLocalTenantContext();

    /** Capturing logging context. */
    private final RecordingLoggingContext loggingContext = new RecordingLoggingContext();

    @Test
    void shouldBindTenantDuringChainAndClearAfterwards() throws ServletException, IOException {

        given(request.getHeader(HEADER)).willReturn(TENANT);

        final TenantFilter filter
            = new TenantFilter(tenantContext, new HeaderTenantIdentifierResolver(HEADER), loggingContext);
        final FilterChain chain = (req, res) -> {

            assertThat(tenantContext.getCurrentTenant()).contains(TENANT);
            assertThat(loggingContext.get(CorrelationKeys.TENANT_ID)).isEqualTo(TENANT);
        };

        filter.doFilter(request, response, chain);

        assertThat(tenantContext.getCurrentTenant()).isEmpty();
        assertThat(loggingContext.get(CorrelationKeys.TENANT_ID)).isNull();
    }

    // A private cache (the browser) keys a reply by its URL; the tenant read from a header changes the reply, so
    // without Vary a client switching tenants would be served the previous tenant's reply.
    @Test
    void shouldVaryTheReplyOnTheTenantHeaderWhenResolvingFromHeader() throws ServletException, IOException {

        given(request.getHeader(HEADER)).willReturn(TENANT);

        final TenantFilter filter
            = new TenantFilter(tenantContext, new HeaderTenantIdentifierResolver(HEADER), loggingContext);

        filter.doFilter(request, response, (req, res) -> {

            // The chain only has to run; the reply headers are set before it.
        });

        then(response).should().addHeader(VARY, HEADER);
    }

    @Test
    void shouldVaryTheReplyOnTheTenantHeaderWhenTheRequestCarriesNone() throws ServletException, IOException {

        final TenantFilter filter
            = new TenantFilter(tenantContext, new HeaderTenantIdentifierResolver(HEADER), loggingContext);

        filter.doFilter(request, response, (req, res) -> {

            // The chain only has to run; the reply headers are set before it.
        });

        then(response).should().addHeader(VARY, HEADER);
    }

    @Test
    void shouldVaryTheReplyOnEveryHeaderCustomResolverReads() throws ServletException, IOException {

        given(request.getHeader(HEADER)).willReturn(null);
        given(request.getHeader(HOST)).willReturn("acme.example.com");
        final TenantFilter filter = new TenantFilter(tenantContext,
            source -> Optional.ofNullable(source.header(HEADER)).or(() -> Optional.ofNullable(source.header(HOST))),
            loggingContext);

        filter.doFilter(request, response, (req, res) -> {

            // The chain only has to run; the reply headers are set before it.
        });

        then(response).should().addHeader(VARY, HEADER);
        then(response).should().addHeader(VARY, HOST);
    }
}
