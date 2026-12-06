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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime configuration for the framework's cache layer, bound
 * to the {@code ultima-nexus.cache.*} property namespace.
 *
 * <p>
 * Properties bound by this record:
 * </p>
 * <ul>
 * <li>{@code ultima-nexus.cache.enabled} — master kill-switch.
 * When {@code false}, every cache auto-config in the framework
 * backs off completely; generated {@code @Cacheable} annotations
 * still exist on services but find no {@code CacheManager} to
 * intercept them, so they degrade to direct method calls. Default
 * {@code true}.</li>
 * <li>{@code ultima-nexus.cache.transaction-aware} — when
 * {@code true} (the default), every framework-managed
 * {@code CacheManager} bean is wrapped in
 * {@code TransactionAwareCacheManagerProxy} so that
 * {@code @CachePut} / {@code @CacheEvict} writes are deferred
 * until the surrounding {@code @Transactional} commits. Without
 * this wrap, a rolled-back transaction leaves the cache holding
 * an entity the database does not, causing read-after-rollback
 * inconsistency. Disable only when you have proven the wrap is
 * unnecessary for your workload (e.g. all cache operations run
 * outside of {@code @Transactional}) or when you supply your own
 * {@code CacheManager} bean.</li>
 * <li>{@code ultima-nexus.cache.default-ttl} — fallback TTL
 * applied to any region that does not override it under
 * {@code ultima-nexus.cache.regions.<region>.ttl}. Default
 * {@code 10m}. Set to a zero duration to mean "no TTL".</li>
 * <li>{@code ultima-nexus.cache.default-max-size} — fallback
 * maximum number of entries per region. Default {@code 10000}.
 * Set to {@code 0} to mean "no size cap".</li>
 * <li>{@code ultima-nexus.cache.regions.<region>.ttl} — per-region
 * TTL override.</li>
 * <li>{@code ultima-nexus.cache.regions.<region>.max-size} —
 * per-region size-cap override.</li>
 * <li>{@code ultima-nexus.cache.tenant.enabled} — opt-in
 * multi-tenant cache-key prefixing. When {@code true} AND a
 * {@code TenantContextAccessor} bean is present, every key the
 * {@code CacheKeyGenerator} builds (for code that uses the
 * {@code EntityCache} port) is prefixed with the current tenant
 * identifier resolved from the accessor. The generated
 * {@code @Cached} service caches do not use it; they are refused
 * for a {@code @TenantScoped} entity. Default {@code false}.</li>
 * </ul>
 *
 * <p>
 * Per-region map keys are the cache region names emitted by the
 * codegen weave (e.g. {@code "company"}, {@code "country"}). Spring
 * Boot's relaxed-binding converts kebab-case property keys to the
 * map identity ({@code company-all} stays as
 * {@code "company-all"}).
 * </p>
 *
 * <p>
 * Bound via constructor-binding ({@code @DefaultValue} on every
 * component) — no setters, no canonical-constructor mutation, no
 * Lombok required.
 * </p>
 *
 * {@snippet :
 * // application.properties
 * // ultima-nexus.cache.enabled = true
 * // ultima-nexus.cache.transaction-aware = true
 * // ultima-nexus.cache.default-ttl = 30m
 * // ultima-nexus.cache.default-max-size = 5000
 * // ultima-nexus.cache.regions.company.ttl = 1h
 * // ultima-nexus.cache.regions.company-all.max-size = 100
 * // ultima-nexus.cache.tenant.enabled = true
 * }
 *
 * @param  enabled          whether the framework's cache layer is
 *                          enabled.
 * @param  transactionAware whether framework-managed
 *                          {@code CacheManager} beans are wrapped
 *                          in
 *                          {@code TransactionAwareCacheManagerProxy}
 *                          so cache writes / evictions are deferred
 *                          until the surrounding transaction
 *                          commits. Default {@code true}.
 * @param  defaultTtl       fallback TTL applied when a region has
 *                          no explicit override.
 * @param  defaultMaxSize   fallback per-region size cap applied
 *                          when a region has no explicit override.
 * @param  regions          per-region overrides, keyed by region
 *                          name.
 * @param  tenant           opt-in multi-tenant cache-key prefixing
 *                          configuration.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.cache")
public record CacheProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("true") boolean transactionAware,
    @DefaultValue("10m") Duration defaultTtl, @DefaultValue("10000") long defaultMaxSize,
    @DefaultValue Map<String, RegionProperties> regions, @DefaultValue TenantProperties tenant) {

    /**
     * Canonical constructor; defensively copies {@code regions} into
     * an insertion-ordered immutable view so the binder's bound
     * map cannot be mutated after the record is constructed.
     *
     * @param enabled          see record components.
     * @param transactionAware see record components.
     * @param defaultTtl       see record components.
     * @param defaultMaxSize   see record components.
     * @param regions          see record components.
     * @param tenant           see record components.
     */
    public CacheProperties {

        regions = Collections.unmodifiableMap(new LinkedHashMap<>(regions));
    }

    /**
     * Per-region overrides bound under
     * {@code ultima-nexus.cache.regions.<region>.*}.
     *
     * @param  ttl     per-region TTL override (overrides
     *                 {@code defaultTtl}). {@code null} means
     *                 inherit the default.
     * @param  maxSize per-region size-cap override (overrides
     *                 {@code defaultMaxSize}). {@code null} means
     *                 inherit the default.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record RegionProperties(@Nullable Duration ttl, @Nullable Long maxSize) {

        // No validation here — null is the "inherit default" signal and is meaningful at this layer.
    }

    /**
     * Multi-tenant cache-key prefixing configuration bound under
     * {@code ultima-nexus.cache.tenant.*}.
     *
     * <p>
     * When {@link #enabled()} is {@code true} AND the application
     * supplies a {@code TenantContextAccessor} bean, the framework's
     * {@code CacheKeyGenerator} is replaced with a tenant-aware
     * wrapper that prefixes every key it builds with
     * {@code tenant:<id>:}, so entries cached through the
     * {@code EntityCache} port under one tenant are never read under
     * another. The generated {@code @Cached} service caches do not
     * use it; they are refused for a {@code @TenantScoped} entity.
     * Default is {@code false} — the application must opt in; the
     * tenancy runtime publishes the accessor, or the application
     * supplies one.
     * </p>
     *
     * @param  enabled whether tenant-aware cache-key prefixing is
     *                 active.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record TenantProperties(@DefaultValue("false") boolean enabled) {

        // Kept a record rather than a bare boolean so further tenancy settings (strategy, claim name)
        // can join it without changing every caller's signature.
    }
}
