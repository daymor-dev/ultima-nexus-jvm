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

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheRegion;

/**
 * Runtime resolver mirroring the codegen-time region derivation
 * the framework applies in {@code ServiceCacheWeave}.
 *
 * <p>
 * Generated services emit a string literal {@code "<region>"} into
 * their {@code @Cacheable} / {@code @CachePut} / {@code @CacheEvict}
 * annotations, so this resolver is what the rest of the runtime
 * (cache warm-up jobs, manual eviction tools, future hybrid
 * coordination) uses to compute the same string for a given
 * entity. Region naming MUST agree across the codegen weave and
 * this runtime helper — both end up reading the cache by the same
 * name.
 * </p>
 *
 * <p>
 * Resolution rules (in order):
 * </p>
 * <ol>
 * <li>If the user supplied an explicit prefix via
 * {@code @Cached(regionPrefix = "...")}, use that prefix
 * verbatim.</li>
 * <li>Else, derive the prefix from the entity simple name by
 * applying {@link CacheRegion#prefixFromEntityName(String)}
 * (lower-snake-case — {@code Company} → {@code company},
 * {@code OrderLine} → {@code order_line}).</li>
 * </ol>
 *
 * <p>
 * Thread-safe and stateless.
 * </p>
 *
 * {@snippet :
 *
 * CacheRegionResolver resolver = new CacheRegionResolver();
 *
 * String byId = resolver.byIdRegion("Company", "");
 * // byId == "company"
 *
 * String custom = resolver.byIdRegion("Company", "tenant-companies");
 * // custom == "tenant-companies"
 *
 * String findAll = resolver.findAllRegion("Company", "");
 * // findAll == "company-all"
 * }
 *
 * @author Malcolm Rozé
 * @see    CacheRegion
 * @since  0.9.0
 */
public final class CacheRegionResolver {

    /**
     * Returns the by-id cache region name for the entity.
     *
     * @param  entitySimpleName the entity's simple class name,
     *                          never {@code null} or empty.
     * @param  configuredPrefix the prefix from
     *                          {@code @Cached(regionPrefix = ...)},
     *                          or empty when not set.
     * @return                  the by-id region name.
     */
    public String byIdRegion(final String entitySimpleName, final String configuredPrefix) {

        return CacheRegion.byId(resolvePrefix(entitySimpleName, configuredPrefix));
    }

    /**
     * Returns the {@code findAll} (collection) cache region name
     * for the entity.
     *
     * @param  entitySimpleName the entity's simple class name,
     *                          never {@code null} or empty.
     * @param  configuredPrefix the prefix from
     *                          {@code @Cached(regionPrefix = ...)},
     *                          or empty when not set.
     * @return                  the {@code findAll} region name.
     */
    public String findAllRegion(final String entitySimpleName, final String configuredPrefix) {

        return CacheRegion.findAll(resolvePrefix(entitySimpleName, configuredPrefix));
    }

    /**
     * Returns the count cache region name for the entity.
     *
     * @param  entitySimpleName the entity's simple class name,
     *                          never {@code null} or empty.
     * @param  configuredPrefix the prefix from
     *                          {@code @Cached(regionPrefix = ...)},
     *                          or empty when not set.
     * @return                  the count region name.
     */
    public String countRegion(final String entitySimpleName, final String configuredPrefix) {

        return CacheRegion.count(resolvePrefix(entitySimpleName, configuredPrefix));
    }

    /**
     * Returns the exists-by-id cache region name for the entity. Kept
     * distinct from the by-id region so the cached existence flag never
     * collides with the cached entity under the shared identifier key.
     *
     * @param  entitySimpleName the entity's simple class name,
     *                          never {@code null} or empty.
     * @param  configuredPrefix the prefix from
     *                          {@code @Cached(regionPrefix = ...)},
     *                          or empty when not set.
     * @return                  the exists-by-id region name.
     */
    public String existsRegion(final String entitySimpleName, final String configuredPrefix) {

        return CacheRegion.exists(resolvePrefix(entitySimpleName, configuredPrefix));
    }

    /**
     * Returns the natural-id cache region name for the entity,
     * following Hibernate's {@code ##NaturalId} convention.
     *
     * @param  entitySimpleName the entity's simple class name,
     *                          never {@code null} or empty.
     * @param  configuredPrefix the prefix from
     *                          {@code @Cached(regionPrefix = ...)},
     *                          or empty when not set.
     * @return                  the natural-id region name.
     */
    public String naturalIdRegion(final String entitySimpleName, final String configuredPrefix) {

        return CacheRegion.naturalId(resolvePrefix(entitySimpleName, configuredPrefix));
    }

    /**
     * Returns the collection-cache region name for a single
     * association field, following Hibernate's
     * {@code <prefix>.<field>} convention.
     *
     * @param  entitySimpleName the entity's simple class name,
     *                          never {@code null} or empty.
     * @param  configuredPrefix the prefix from
     *                          {@code @Cached(regionPrefix = ...)},
     *                          or empty when not set.
     * @param  fieldName        the association field's simple
     *                          name, never {@code null} or empty.
     * @return                  the collection-cache region name.
     */
    public
        String collectionRegion(final String entitySimpleName, final String configuredPrefix, final String fieldName) {

        return CacheRegion.collection(resolvePrefix(entitySimpleName, configuredPrefix), fieldName);
    }

    private static String resolvePrefix(final String entitySimpleName, final String configuredPrefix) {

        Objects.requireNonNull(entitySimpleName, "entitySimpleName");
        Objects.requireNonNull(configuredPrefix, "configuredPrefix");

        if (configuredPrefix.isBlank()) {

            return CacheRegion.prefixFromEntityName(entitySimpleName);
        }
        return configuredPrefix;
    }
}
