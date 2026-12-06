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
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TokenTenant;

/**
 * Servlet filter that binds the tenant named by the authenticated caller's validated token.
 *
 * <p>
 * It must run after the request is authenticated — the auto-configuration places it inside Spring Security's
 * filter chain, after the authentication filters and before authorization — because the tenant is read from the
 * principal the chain established: a filter running earlier sees nobody and would bind nothing. The tenant is never
 * taken from a header; the rule it applies is
 * {@link TokenTenant}'s:
 * </p>
 * <ul>
 * <li>an anonymous request runs with no tenant bound;</li>
 * <li>a caller whose token names no tenant is refused with {@code 403} ({@code tenant_claim_required});</li>
 * <li>a tenant header that disagrees with the token is refused with {@code 403} ({@code tenant_mismatch});</li>
 * <li>otherwise the token's tenant is bound onto the tenant context and the logging context for the rest of the
 * request, and cleared afterwards.</li>
 * </ul>
 *
 * <p>
 * The reply names the tenant header in {@code Vary}: whether it agrees with the token changes the reply.
 * </p>
 *
 * {@snippet :
 *
 * Filter filter
 *     = new ClaimTenantFilter(tenantContext, loggingContext, securityContextAccessor, "tenant_id", "X-Tenant-Id");
 * }
 *
 * @author Malcolm Rozé
 * @see    TokenTenant
 * @since  0.9.0
 */
public final class ClaimTenantFilter extends OncePerRequestFilter {

    /** The per-thread tenant holder the token's tenant is bound into. */
    private final TenantContext tenantContext;

    /** The logging context the tenant id is bound onto. */
    private final LoggingContext loggingContext;

    /** The accessor exposing the authenticated caller's claims. */
    private final SecurityContextAccessor securityContextAccessor;

    /** The claim naming the tenant. */
    private final String claimName;

    /** The header a caller may name a tenant in; it must agree with the token. */
    private final String headerName;

    /**
     * Creates the filter.
     *
     * @param tenantContext           the per-thread tenant holder.
     * @param loggingContext          the logging context the tenant id is bound onto.
     * @param securityContextAccessor the accessor exposing the authenticated caller's claims.
     * @param claimName               the claim naming the tenant.
     * @param headerName              the header a caller may name a tenant in.
     */
    public ClaimTenantFilter(
        final TenantContext tenantContext, final LoggingContext loggingContext,
        final SecurityContextAccessor securityContextAccessor, final String claimName, final String headerName) {

        super();
        this.tenantContext = Objects.requireNonNull(tenantContext, "tenantContext");
        this.loggingContext = Objects.requireNonNull(loggingContext, "loggingContext");
        this.securityContextAccessor = Objects.requireNonNull(securityContextAccessor, "securityContextAccessor");
        this.claimName = Objects.requireNonNull(claimName, "claimName");
        this.headerName = Objects.requireNonNull(headerName, "headerName");
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain)
        throws ServletException, IOException {

        response.addHeader(HttpHeaders.VARY, headerName);
        final TokenTenant tenant
            = TokenTenant.resolve(securityContextAccessor.currentPrincipal().map(Principal::claims).orElse(null),
                claimName, request.getHeader(headerName));

        switch (tenant) {

            case final TokenTenant.Refused refused -> refuse(response, refused);
            case final TokenTenant.Bound bound -> TenantBinding.run(tenantContext, loggingContext, bound.tenant(),
                () -> filterChain.doFilter(request, response));
            case final TokenTenant.Anonymous ignored -> TenantBinding.run(tenantContext, loggingContext, null,
                () -> filterChain.doFilter(request, response));
        }
    }

    private static void refuse(final HttpServletResponse response, final TokenTenant.Refused refused)
        throws IOException {

        final byte[] body = refused.problemDocument().getBytes(StandardCharsets.UTF_8);

        response.setStatus(TokenTenant.Refused.STATUS);
        response.setContentType(TokenTenant.Refused.MEDIA_TYPE);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }
}
