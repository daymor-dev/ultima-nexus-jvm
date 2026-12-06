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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Caches a delegate {@link TenantCorsOriginResolver}'s lookups so the
 * tenant-origin resolution runs once per tenant rather than once per
 * cross-origin request.
 *
 * <p>
 * The CORS source is consulted on every cross-origin and pre-flight
 * request, on the hot request path; a dynamic resolver backed by a
 * database or a tenant registry would otherwise issue a lookup each
 * time. This decorator memoises the per-tenant result (including the
 * "no policy" answer, so a tenant with no configured origins is not
 * re-resolved on every request). The cache is unbounded by design —
 * the tenant population is small and stable; an application needing
 * eviction supplies its own caching resolver bean.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantCorsOriginResolver
 * @since  0.9.0
 */
public final class CachingTenantCorsOriginResolver implements TenantCorsOriginResolver {

    /** The resolver whose lookups are memoised. */
    private final TenantCorsOriginResolver delegate;

    /** Per-tenant memoised origin lists keyed by tenant id. */
    private final ConcurrentMap<String, Optional<List<String>>> cache = new ConcurrentHashMap<>();

    /**
     * Creates a caching resolver wrapping {@code delegate}.
     *
     * @param delegate the resolver to memoise.
     */
    public CachingTenantCorsOriginResolver(final TenantCorsOriginResolver delegate) {

        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public Optional<List<String>> originsFor(final String tenant) {

        return cache.computeIfAbsent(tenant, delegate::originsFor);
    }
}
