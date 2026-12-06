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

import java.util.Objects;

/**
 * Marks a cache region's underlying entity as immutable — entries
 * never need eviction.
 *
 * <p>
 * Pairs with the framework's {@code @Persistence(immutable = true)}
 * annotation: the generated service for an immutable entity skips
 * every {@code @CacheEvict} / {@code @CachePut} (there are no
 * mutations to invalidate), and the eventual Hibernate L2 codegen
 * weave will emit {@code @Cache(usage = READ_ONLY)} for these
 * entities. This record exposes that contract to runtime
 * consumers that need to ask "should I treat this region as
 * write-once?" — for example a future cache warm-up coordinator
 * that pre-loads immutable reference data once and never
 * refreshes.
 * </p>
 *
 * <p>
 * Carries the region name and a single boolean. Held by an
 * application bean (typically registered by an auto-config that
 * walks {@code @Persistence(immutable = true)} entities at startup);
 * not produced by the codegen weave directly.
 * </p>
 *
 * {@snippet :
 *
 * ImmutableCachePolicy countryPolicy = new ImmutableCachePolicy("country", true);
 *
 * if (countryPolicy.immutable()) {
 *
 *     // skip the scheduled invalidator
 * }
 * }
 *
 * @param  region    the cache region name (matches the codegen
 *                   weave's region literal — typically the
 *                   lower-snake entity name).
 * @param  immutable whether the underlying entity is immutable.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record ImmutableCachePolicy(String region, boolean immutable) {

    /**
     * Canonical constructor enforcing a non-blank region name.
     *
     * @param region    see record components.
     * @param immutable see record components.
     */
    public ImmutableCachePolicy {

        Objects.requireNonNull(region, "region");

        if (region.isBlank()) {

            throw new IllegalArgumentException("region must not be blank");
        }
    }
}
