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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Per-tier and per-operation cache toggle for {@link Cached}.
 *
 * <p>
 * {@link Cached} maps onto two independent cache tiers (JPA L2
 * second-level cache emitted as
 * {@code @org.hibernate.annotations.Cache} on the generated
 * entity, and Spring's L3 application-level cache emitted as
 * {@code @org.springframework.cache.annotation.Cacheable} /
 * {@code @CacheEvict} on the generated service methods) and a
 * configurable subset of CRUD operations. {@code CacheTier}
 * controls whether each emission happens.
 * </p>
 *
 * <p>
 * {@link #ON} means "emit the corresponding cache annotation";
 * {@link #OFF} means "do not emit it". {@code OFF} on a tier
 * suppresses every cache annotation that tier would otherwise
 * produce; {@code OFF} on a single operation (via
 * {@link CacheOperations}) leaves the surrounding tier active for
 * the other operations.
 * </p>
 *
 * {@snippet :
 * // Cache findById but not findAll (the entity has hot reads
 * // plus frequent writes — region-wide eviction would thrash).
 * @GenerateStack
 * @Cached(operations = @CacheOperations(findAll = CacheTier.OFF))
 * public record HotEntity(@Nullable UUID id, String body) {}
 *
 * // Cache the JPA L2 tier only, no Spring service-tier wrapping.
 * @GenerateStack
 * @Cached(service = CacheTier.OFF)
 * public record LookupRow(@Nullable UUID id, String code, String label) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Cached
 * @see    CacheOperations
 * @since  0.9.0
 */
public enum CacheTier {

    /**
     * The cache annotation is emitted on the generated entity or
     * service method.
     *
     * <p>
     * This is the default for every tier and every operation —
     * presence of {@link Cached} on an entity opts into caching
     * across the board unless an explicit {@link #OFF} narrows
     * the scope.
     * </p>
     */
    ON,

    /**
     * The cache annotation is suppressed for the corresponding
     * tier or operation.
     *
     * <p>
     * Use to opt a single CRUD operation out of caching (via
     * {@link CacheOperations}) or to disable a whole tier (via
     * {@link Cached#jpa()} or {@link Cached#service()}). The
     * annotation itself stays in source so other operations and
     * tiers continue to be processed.
     * </p>
     */
    OFF
}
