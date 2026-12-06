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
 * Caffeine-specific cache auto-configuration.
 *
 * <p>
 * Reads the framework's
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheProperties}
 * record, derives a per-region
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineRegionSpec}
 * map from it, and registers a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineCacheCustomizer}
 * bean so Spring Boot's auto-detected
 * {@code CaffeineCacheManager} ends up with the right TTL /
 * maximum-size policy on each region.
 * </p>
 *
 * <p>
 * Gated on Caffeine on the classpath
 * ({@code @ConditionalOnClass(CaffeineCacheManager.class)}). When
 * Caffeine is not present this auto-config is silently absent —
 * users of a different provider (Redis, Hazelcast, ...) are not
 * impacted.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.cache.caffeine;

import org.jspecify.annotations.NullMarked;
