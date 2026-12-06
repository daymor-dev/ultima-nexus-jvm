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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * A {@link CorsConfigurationSource} that resolves the allowed origins
 * from the current tenant, falling back to the application-wide policy.
 *
 * <p>
 * On each cross-origin request it reads the tenant bound by the tenant
 * filter from the {@link TenantContext}. When a tenant is active and the
 * {@link TenantCorsOriginResolver} returns origins for it, this returns
 * a copy of the global {@link CorsConfiguration} with the origin
 * allow-list replaced by that tenant's origins — confining the tenant's
 * browser clients to their own origins. When no tenant is bound, or the
 * tenant has no tenant-specific origins, it returns the unmodified
 * global policy, so untenanted and unconfigured requests behave exactly
 * as the single-policy CORS source.
 * </p>
 *
 * <p>
 * Only the origin dimension is tenant-scoped; methods, headers,
 * exposed-headers, credentials, and max-age stay at the application-wide
 * values — those rarely differ per tenant and keeping them global keeps
 * the policy auditable.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantCorsOriginResolver
 * @see    TenantContext
 * @since  0.9.0
 */
public final class TenantAwareCorsConfigurationSource implements CorsConfigurationSource {

    /** The application-wide CORS policy used as the base and fallback. */
    private final CorsConfiguration baseConfiguration;

    /** The per-thread tenant holder read on each request. */
    private final TenantContext tenantContext;

    /** Resolves a tenant's allowed origins. */
    private final TenantCorsOriginResolver originResolver;

    /**
     * Creates a tenant-aware source over the application-wide policy.
     *
     * @param baseConfiguration the application-wide CORS policy used as
     *                          the base and the fallback.
     * @param tenantContext     the per-thread tenant holder.
     * @param originResolver    resolves a tenant's allowed origins.
     */
    public TenantAwareCorsConfigurationSource(
        final CorsConfiguration baseConfiguration, final TenantContext tenantContext,
        final TenantCorsOriginResolver originResolver) {

        this.baseConfiguration = Objects.requireNonNull(baseConfiguration, "baseConfiguration");
        this.tenantContext = Objects.requireNonNull(tenantContext, "tenantContext");
        this.originResolver = Objects.requireNonNull(originResolver, "originResolver");
    }

    @Override
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP",
        justification = "Spring's CorsConfigurationSource contract returns the CorsConfiguration for the "
            + "framework's read-only CORS processor to consult; the base policy is shared by design, "
            + "exactly as Spring's own UrlBasedCorsConfigurationSource returns its stored configuration.")
    public @Nullable CorsConfiguration getCorsConfiguration(final @Nullable HttpServletRequest request) {

        final Optional<List<String>> tenantOrigins
            = tenantContext.getCurrentTenant().map(Object::toString).flatMap(originResolver::originsFor);

        if (tenantOrigins.isEmpty()) {

            return baseConfiguration;
        }

        final CorsConfiguration scoped = new CorsConfiguration(baseConfiguration);

        scoped.setAllowedOrigins(tenantOrigins.get());
        return scoped;
    }
}
