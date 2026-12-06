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
 * Vendor-neutral application-layer cache contracts.
 *
 * <p>
 * Exposes the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.EntityCache}
 * port that loads, stores, and evicts cached entity instances keyed
 * by the entity's strongly-typed identifier, the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.CacheKeyGenerator}
 * port that turns an identifier into the cache key the port consumes
 * (record-friendly, tenant-aware), the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.CacheRegion}
 * record naming the framework's by-id / collection / natural-id
 * regions consistently across providers, and the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics}
 * record carrying hit, miss, and eviction counts for observability.
 * </p>
 *
 * <p>
 * Backend-specific implementations live in
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.cache} and
 * its per-vendor extensions ({@code -caffeine}, {@code -redis},
 * {@code -hybrid}). This package carries no Spring / JCache
 * dependency so the same application code compiles against a future
 * Quarkus / Micronaut backend that supplies its own
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.EntityCache}
 * implementation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.cache;

import org.jspecify.annotations.NullMarked;
