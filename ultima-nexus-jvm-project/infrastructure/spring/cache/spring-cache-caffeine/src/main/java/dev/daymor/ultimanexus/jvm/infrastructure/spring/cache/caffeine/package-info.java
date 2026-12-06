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
 * Caffeine adapter for the framework's Spring Cache bridge.
 *
 * <p>
 * Ships two collaborators consumed by the auto-config layer:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineRegionSpec}
 * — an immutable carrier describing a single region's TTL and
 * maximum-size knobs.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineCacheCustomizer}
 * — a Spring Boot
 * {@code org.springframework.boot.cache.autoconfigure.CacheManagerCustomizer}
 * that walks the framework's per-region specs and calls
 * {@code CaffeineCacheManager#registerCustomCache(name, Caffeine.build())}
 * for each one, so generated services that consult a region get
 * the right TTL / size policy.</li>
 * </ul>
 *
 * <p>
 * This module deliberately depends only on Caffeine + Spring Boot's
 * cache autoconfigure surface; it does NOT depend on the
 * framework's {@code configuration-spring-cache} module to avoid a
 * circular layering. The auto-config module reads
 * {@code ultima-nexus.cache.*} properties and constructs the
 * customizer from the resolved specs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine;

import org.jspecify.annotations.NullMarked;
