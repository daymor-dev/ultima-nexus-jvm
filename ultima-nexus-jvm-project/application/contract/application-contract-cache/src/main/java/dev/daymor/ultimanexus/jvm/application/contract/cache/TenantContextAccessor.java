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

package dev.daymor.ultimanexus.jvm.application.contract.cache;

import java.util.Optional;

/**
 * Vendor-neutral port returning the tenant identifier active on the
 * current thread (request, message, scheduled job) so a tenant-aware
 * {@link CacheKeyGenerator} can prefix the keys it builds with it.
 *
 * <p>
 * The framework's tenant-aware
 * {@link CacheKeyGenerator} composition consults this port whenever
 * it builds a cache key. When the accessor returns an empty
 * Optional (no tenant context on the current thread) the cache key
 * has no tenant prefix and behaves identically to the single-tenant
 * baseline.
 * </p>
 *
 * <p>
 * It scopes only the keys built through {@link CacheKeyGenerator}, that
 * is code that uses the {@link EntityCache} port directly. The caches the
 * generated services declare for {@code @Cached} are keyed by Spring's
 * own key expressions and never see this generator; for a
 * {@code @TenantScoped} entity the generated service asks the persistence
 * layer, which confines the rows to the tenant, whether the caller may read
 * the row before it serves a cached payload.
 * </p>
 *
 * <p>
 * The tenancy runtime ({@code ultima-nexus.tenancy.enabled}) publishes
 * one backed by the request's tenant context. Without it, applications
 * supply their own implementation as a Spring bean (typically
 * request-scoped, reading the tenant from a header, JWT claim,
 * sub-domain, or a thread-local seeded by an upstream interceptor).
 * Without an accessor bean on the context,
 * tenant-aware caching back-offs to the single-tenant default
 * (gated by the {@code ultima-nexus.cache.tenant.enabled} property).
 * </p>
 *
 * <p>
 * Implementations MUST be thread-safe — the accessor is shared
 * across every request thread. They SHOULD be cheap: the accessor
 * is called once per cache lookup, on the hot read path.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * @RequestScope
 * class HeaderTenantContextAccessor implements TenantContextAccessor {
 *
 *     private final HttpServletRequest request;
 *
 *     HeaderTenantContextAccessor(HttpServletRequest request) {
 *
 *         this.request = request;
 *     }
 *
 *     @Override
 *     public Optional<Object> currentTenant() {
 *
 *         return Optional.ofNullable(request.getHeader("X-Tenant-Id"));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CacheKeyGenerator
 * @since  0.9.0
 */
@FunctionalInterface
public interface TenantContextAccessor {

    /**
     * Returns the tenant identifier active on the current thread, or
     * an empty {@link Optional} when no tenant context is active.
     *
     * <p>
     * The returned object is stringified by the framework's
     * tenant-aware cache-key generator via {@link Object#toString()}
     * — return a value with a stable, deterministic string form
     * (String, UUID, Long, or a record). Returning a value with a
     * randomised {@code toString} would make every cache lookup a
     * miss.
     * </p>
     *
     * @return the current tenant identifier, or empty when no
     *         tenant context is active.
     */
    Optional<Object> currentTenant();
}
