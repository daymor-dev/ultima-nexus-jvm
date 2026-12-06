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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;

/**
 * Servlet filter that establishes the request's tenant once at the
 * edge: it resolves the tenant identifier through the configured
 * {@link TenantIdentifierResolver}, binds it into the per-thread
 * {@link TenantContext} and onto the shared {@link LoggingContext} as
 * {@link CorrelationKeys#TENANT_ID tenant.id}, then clears both when
 * the request completes.
 *
 * <p>
 * Binding here, before controllers and the persistence layer run,
 * means everything downstream — services, the cache key generator, the
 * Hibernate tenant resolver, logging, and observability — reads one
 * source of truth without the tenant being threaded through method
 * signatures. A request the resolver cannot attribute to a tenant runs
 * with no tenant bound, and a store confining rows by tenant refuses it.
 * </p>
 *
 * <p>
 * The filter reads the request only, before it is authenticated: a
 * tenant taken from the caller's token is bound by
 * {@link ClaimTenantFilter}, which runs after authentication.
 * </p>
 *
 * <p>
 * Every request header the resolver reads is named in the reply's
 * {@code Vary} header, whether the request carried it or not: the tenant
 * it carries changes the reply, and a cache that keys a reply by its URL
 * alone (a browser's private cache) would otherwise serve one tenant's
 * reply to a request for another (RFC 9110, section 12.5.5).
 * </p>
 *
 * <p>
 * The filter clears the tenant binding in a {@code finally} block so a
 * pooled servlet thread never carries one request's tenant into the
 * next. It removes only its own {@code tenant.id} logging key rather
 * than clearing the whole logging context, keeping it order-independent
 * with the correlation-id filter that owns the final
 * {@link LoggingContext#clear()}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @see    TenantIdentifierResolver
 * @since  0.9.0
 */
public final class TenantFilter extends OncePerRequestFilter {

    /** The per-thread tenant holder the resolved tenant is bound into. */
    private final TenantContext tenantContext;

    /** The strategy extracting the tenant from the request. */
    private final TenantIdentifierResolver tenantIdentifierResolver;

    /** The logging context the tenant id is bound onto. */
    private final LoggingContext loggingContext;

    /**
     * Creates the filter wired with the collaborators it resolves and
     * binds the tenant through.
     *
     * @param tenantContext            the per-thread tenant holder the
     *                                 resolved tenant is bound into.
     * @param tenantIdentifierResolver the strategy extracting the
     *                                 tenant from the request.
     * @param loggingContext           the logging context the tenant id
     *                                 is bound onto.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "All collaborators are injected singleton shared beans, not encapsulated state.")
    public TenantFilter(
        final TenantContext tenantContext, final TenantIdentifierResolver tenantIdentifierResolver,
        final LoggingContext loggingContext) {

        super();
        this.tenantContext = tenantContext;
        this.tenantIdentifierResolver = tenantIdentifierResolver;
        this.loggingContext = loggingContext;
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain)
        throws ServletException, IOException {

        final HttpTenantResolutionSource source = new HttpTenantResolutionSource(request);
        final Optional<String> tenant = tenantIdentifierResolver.resolve(source);

        source.headersRead().forEach(name -> response.addHeader(HttpHeaders.VARY, name));
        TenantBinding.run(tenantContext, loggingContext, tenant.orElse(null),
            () -> filterChain.doFilter(request, response));
    }
}
