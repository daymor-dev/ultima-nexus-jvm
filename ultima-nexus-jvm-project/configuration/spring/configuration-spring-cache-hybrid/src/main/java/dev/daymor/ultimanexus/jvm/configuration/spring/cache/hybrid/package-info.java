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
 * Hybrid two-tier cache auto-configuration.
 *
 * <p>
 * Wires the framework's
 * {@code TwoTierCacheManager} composing a Caffeine near-cache
 * and a Redis far-cache, with Redis pub/sub cross-node
 * invalidation.
 * </p>
 *
 * <p>
 * Opt-in via {@code ultima-nexus.cache.hybrid.enabled=true}.
 * Defaults to disabled because the hybrid wires a
 * {@code @Primary CacheManager} that overrides whatever
 * single-tier choice Spring Boot's cache cascade would
 * have picked.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.cache.hybrid;

import org.jspecify.annotations.NullMarked;
