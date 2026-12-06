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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache;

import java.io.Serializable;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheKeyGenerator;
import dev.daymor.ultimanexus.jvm.application.contract.cache.TenantContextAccessor;

/**
 * {@link CacheKeyGenerator} decorator that prepends the current
 * tenant identifier resolved from a {@link TenantContextAccessor} to
 * the wrapped generator's key, producing keys of the form
 * {@code "tenant:<id>:<entity-key>"}, so entries cached through the
 * {@code EntityCache} port under one tenant are never read under
 * another.
 *
 * <p>
 * It scopes only the keys built through {@link CacheKeyGenerator}. The
 * caches the generated services declare for {@code @Cached} are keyed by
 * Spring's own key expressions and never see this generator; for a
 * {@code @TenantScoped} entity the generated service asks the persistence
 * layer, which confines the rows to the tenant, whether the caller may read
 * the row before it serves a cached payload.
 * </p>
 *
 * <p>
 * When the accessor returns an empty Optional (no tenant context on
 * the current thread — for example a background scheduled job or a
 * test that did not seed the context) the key falls through to the
 * wrapped generator's output unchanged. This preserves cache
 * behaviour for single-tenant operations running inside an otherwise
 * multi-tenant application.
 * </p>
 *
 * <p>
 * Thread-safe — delegates both to the wrapped generator and to the
 * accessor, both of which must themselves be thread-safe per their
 * SPI contracts.
 * </p>
 *
 * {@snippet :
 *
 * CacheKeyGenerator<UUID> base = new EntityCacheKeyGenerator<>();
 *
 * TenantContextAccessor tenant = () -> Optional.of("acme-corp");
 *
 * CacheKeyGenerator<UUID> generator = new TenantAwareCacheKeyGenerator<>(base, tenant);
 *
 * String key = generator.toKey(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
 * // key == "tenant:acme-corp:123e4567-e89b-12d3-a456-426614174000"
 * }
 *
 * @param  <I> the identifier type, {@link Comparable} and
 *             {@link Serializable} like every framework identifier.
 * @author     Malcolm Rozé
 * @see        TenantContextAccessor
 * @see        EntityCacheKeyGenerator
 * @since      0.9.0
 */
public final class TenantAwareCacheKeyGenerator<I extends Comparable<? super I> & Serializable>
    implements CacheKeyGenerator<I> {

    /** Prefix marker — kept off the constructor for line-length compliance. */
    private static final String PREFIX = "tenant:";

    /** Separator between tenant id and the wrapped generator's key. */
    private static final char SEPARATOR = ':';

    /** Wrapped generator that produces the entity-level key. */
    private final CacheKeyGenerator<I> delegate;

    /** Accessor returning the active tenant identifier. */
    private final TenantContextAccessor tenantAccessor;

    /**
     * Constructs a tenant-aware generator delegating to
     * {@code delegate} and consulting {@code tenantAccessor} on each
     * lookup.
     *
     * @param delegate       the wrapped generator producing the
     *                       entity-level key, never {@code null}.
     * @param tenantAccessor the accessor returning the active tenant
     *                       identifier, never {@code null}.
     */
    public TenantAwareCacheKeyGenerator(
        final CacheKeyGenerator<I> delegate, final TenantContextAccessor tenantAccessor) {

        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.tenantAccessor = Objects.requireNonNull(tenantAccessor, "tenantAccessor");
    }

    @Override
    public String toKey(final I identifier) {

        final String baseKey = delegate.toKey(identifier);
        return tenantAccessor.currentTenant().map(tenant -> PREFIX + tenant + SEPARATOR + baseKey).orElse(baseKey);
    }
}
