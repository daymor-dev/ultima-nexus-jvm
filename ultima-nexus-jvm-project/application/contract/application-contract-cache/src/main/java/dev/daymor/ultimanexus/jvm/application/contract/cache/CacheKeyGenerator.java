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

import java.io.Serializable;

/**
 * Vendor-neutral port producing cache keys for an entity's
 * strongly-typed identifier.
 *
 * <p>
 * Implementations turn the identifier (UUID, Long, String, or a
 * strongly-typed wrapper record) into the value the underlying
 * {@link EntityCache} stores against. The default framework
 * implementation calls {@code Object.toString()} on the identifier,
 * which works for every {@link Comparable} +
 * {@link java.io.Serializable} type the framework supports
 * (records have a structural {@code toString} that produces stable
 * keys; primitives and standard types do too).
 * </p>
 *
 * <p>
 * <b>Tenant scoping</b>: when the entity carries
 * {@code @TenantScoped}, the implementation prepends the
 * current tenant identifier to the key so cached entries cannot
 * leak across tenants. The framework's default is the no-tenant
 * implementation; enabling multi-tenancy wires the tenant-aware one.
 * </p>
 *
 * <p>
 * Implementations MUST be deterministic — the same identifier MUST
 * always yield the same key for the same tenant context. Cache
 * correctness depends on this contract: a non-deterministic key
 * generator would treat every lookup as a miss.
 * </p>
 *
 * <p>
 * Implementations MUST be thread-safe — the key generator is shared
 * across every request thread.
 * </p>
 *
 * {@snippet :
 *
 * CacheKeyGenerator<UUID> generator = CacheKeyGenerator.byToString();
 *
 * String key = generator.toKey(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
 * }
 *
 * @param  <I> the entity's identifier type, {@link Comparable} and
 *             {@link Serializable} like every framework identifier.
 * @author     Malcolm Rozé
 * @see        EntityCache
 * @since      0.9.0
 */
@FunctionalInterface
public interface CacheKeyGenerator<I extends Comparable<? super I> & Serializable> {

    /**
     * Returns a {@link CacheKeyGenerator} that produces keys by
     * calling {@code Object.toString()} on the identifier.
     *
     * <p>
     * Works for every framework identifier shape (UUID, Long,
     * String, strongly-typed wrapper records) because the
     * framework requires identifiers to be {@link Comparable} +
     * {@link Serializable} and Java records produce a structural
     * {@code toString}. Non-record identifiers must supply a
     * stable {@code toString} for cache correctness.
     * </p>
     *
     * @param  <I> the identifier type.
     * @return     a shared key generator that calls
     *             {@code Object.toString()} on the identifier.
     */
    static <I extends Comparable<? super I> & Serializable> CacheKeyGenerator<I> byToString() {

        return Object::toString;
    }

    /**
     * Turns the identifier into the cache key the underlying
     * provider stores against.
     *
     * @param  identifier the entity identifier, never {@code null}.
     * @return            the cache key, never {@code null}.
     */
    String toKey(I identifier);
}
