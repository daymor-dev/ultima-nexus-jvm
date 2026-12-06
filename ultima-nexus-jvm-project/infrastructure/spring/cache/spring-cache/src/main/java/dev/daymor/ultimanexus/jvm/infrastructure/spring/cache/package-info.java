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

/**
 * Spring Cache bridge for the framework's vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.EntityCache}
 * SPI.
 *
 * <p>
 * The framework's primary cache surface is the codegen weave that
 * decorates generated {@code @Service} methods with Spring Cache's
 * {@code @Cacheable} / {@code @CachePut} / {@code @CacheEvict}
 * annotations. Those annotations bind to whichever
 * {@code org.springframework.cache.CacheManager} is on the
 * classpath (auto-detected by Spring Boot's cache
 * auto-configuration cascade — Caffeine, Redis, Hazelcast,
 * Infinispan, JCache, ...). This package does NOT re-implement
 * that flow.
 * </p>
 *
 * <p>
 * What it does provide:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.SpringEntityCache}
 * — a thin {@code EntityCache} bridge over a Spring
 * {@code Cache}, exposed for code that needs explicit cache access
 * outside the {@code @Cacheable} interceptor flow (cache warm-up
 * tasks, region-wide manual invalidation, future hybrid two-tier
 * coordination).</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.EntityCacheKeyGenerator}
 * — the framework default
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.CacheKeyGenerator}
 * implementation (delegates to {@code Object#toString()}).</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.CacheRegionResolver}
 * — derives the per-entity cache region name from an entity simple
 * name and an optional explicit prefix, agreeing with the
 * codegen-time region the
 * {@code ServiceCacheWeave} emits.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.ImmutableCachePolicy}
 * — a small carrier marking a region as immutable so consumers can
 * skip eviction emission entirely (pairs with
 * {@code @Persistence(immutable = true)}).</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache;

import org.jspecify.annotations.NullMarked;
