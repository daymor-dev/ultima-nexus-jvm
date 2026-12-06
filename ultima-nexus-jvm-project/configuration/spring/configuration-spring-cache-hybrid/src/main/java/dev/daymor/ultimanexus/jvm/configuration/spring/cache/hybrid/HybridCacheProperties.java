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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.hybrid;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime configuration for the framework's hybrid two-tier
 * cache, bound to the {@code ultima-nexus.cache.hybrid.*}
 * property namespace.
 *
 * <p>
 * Properties bound by this record:
 * </p>
 * <ul>
 * <li>{@code ultima-nexus.cache.hybrid.enabled} — opt-in
 * toggle. Defaults to {@code false} — the hybrid module ships
 * an explicit dependency on both Caffeine and Redis, so the
 * absence-of-classpath cue Spring Boot uses elsewhere does not
 * apply here. Set to {@code true} to wire the
 * {@code TwoTierCacheManager} as the primary {@code CacheManager}.</li>
 * <li>{@code ultima-nexus.cache.hybrid.invalidation-channel} —
 * the Redis pub/sub channel name used for cross-node near-cache
 * invalidation. Default {@code "ultima-nexus.cache.invalidate"}.
 * Two JVMs that should share invalidation MUST use the same
 * channel name.</li>
 * </ul>
 *
 * @param  enabled             whether the hybrid two-tier cache
 *                             is opted in.
 * @param  invalidationChannel the Redis pub/sub channel name
 *                             used for cross-node near-cache
 *                             invalidation.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.cache.hybrid")
public record HybridCacheProperties(
    @DefaultValue("false") boolean enabled, @DefaultValue("ultima-nexus.cache.invalidate") String invalidationChannel) {

    // Constructor-binding with @DefaultValue covers all components.
}
