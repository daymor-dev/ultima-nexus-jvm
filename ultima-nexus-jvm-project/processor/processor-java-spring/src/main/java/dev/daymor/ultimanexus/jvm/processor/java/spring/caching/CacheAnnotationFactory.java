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

package dev.daymor.ultimanexus.jvm.processor.java.spring.caching;

import com.squareup.javapoet.AnnotationSpec;

/**
 * Builds the Spring Cache annotations emitted by
 * {@link ServiceCacheWeave}.
 *
 * <p>
 * Sibling helper extracted from the weave to keep responsibilities
 * narrow: the weave owns method-shape decisions (which CRUD
 * override is emitted, its parameter list, its delegation body),
 * and this factory owns annotation-shape decisions (which cache
 * regions are wrapped in {@code @Caching}, how a {@code @CachePut}
 * differs from a {@code @CacheEvict}, what {@code @CacheEvict(
 * allEntries = true)} looks like for an auxiliary region).
 * Splitting the two keeps each class focused enough to stay under
 * the framework's PMD God-Class threshold.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ServiceCacheWeave
 * @since  0.9.0
 */
final class CacheAnnotationFactory {

    /** {@code @Cacheable.cacheNames} attribute name. */
    static final String CACHE_NAMES = "cacheNames";

    /** {@code @Cacheable.key} attribute name. */
    static final String KEY = "key";

    /** {@code @Cacheable.sync} attribute name. */
    static final String SYNC = "sync";

    /** {@code @CacheEvict.allEntries} attribute name. */
    static final String ALL_ENTRIES = "allEntries";

    /** {@code @Caching.evict} member name (declares the nested {@code @CacheEvict} list). */
    static final String EVICT_MEMBER = "evict";

    /** {@code @Caching.put} member name (declares the nested {@code @CachePut} list). */
    static final String PUT_MEMBER = "put";

    private CacheAnnotationFactory() {

        // Not instantiable
    }

    /**
     * Builds a {@code @Cacheable} annotation targeting a single
     * region with the given SpEL key. Emits {@code sync = true}
     * when stampede protection is enabled on the per-entity
     * configuration.
     *
     * @param  region     the cache region name.
     * @param  spelKey    the SpEL key expression.
     * @param  syncOnMiss whether to emit {@code sync = true}.
     * @return            the constructed annotation.
     */
    static AnnotationSpec cacheable(final String region, final String spelKey, final boolean syncOnMiss) {

        final AnnotationSpec.Builder builder = AnnotationSpec.builder(SpringCacheClassNames.CACHEABLE)
            .addMember(CACHE_NAMES, "$S", region)
            .addMember(KEY, "$S", spelKey);

        if (syncOnMiss) {

            builder.addMember(SYNC, "$L", true);
        }
        return builder.build();
    }

    /**
     * Builds a {@code @CachePut} annotation on the given region
     * keyed by the given SpEL expression.
     *
     * @param  region  the cache region name.
     * @param  spelKey the SpEL key expression.
     * @return         the constructed annotation.
     */
    static AnnotationSpec cachePut(final String region, final String spelKey) {

        return AnnotationSpec.builder(SpringCacheClassNames.CACHE_PUT)
            .addMember(CACHE_NAMES, "$S", region)
            .addMember(KEY, "$S", spelKey)
            .build();
    }

    /**
     * Builds a {@code @CacheEvict(allEntries = true)} annotation on
     * the given region.
     *
     * @param  region the cache region name.
     * @return        the constructed annotation.
     */
    static AnnotationSpec evictAllEntriesOn(final String region) {

        return AnnotationSpec.builder(SpringCacheClassNames.CACHE_EVICT)
            .addMember(CACHE_NAMES, "$S", region)
            .addMember(ALL_ENTRIES, "$L", true)
            .build();
    }

    /**
     * Builds a {@code @CacheEvict} annotation on the given region
     * keyed by the given SpEL expression. Used by the
     * {@code deleteById} override.
     *
     * @param  region  the cache region name.
     * @param  spelKey the SpEL key expression.
     * @return         the constructed annotation.
     */
    static AnnotationSpec evictByKey(final String region, final String spelKey) {

        return AnnotationSpec.builder(SpringCacheClassNames.CACHE_EVICT)
            .addMember(CACHE_NAMES, "$S", region)
            .addMember(KEY, "$S", spelKey)
            .build();
    }

    /**
     * Wraps the given by-id annotation ({@code @CachePut} or
     * {@code @CacheEvict}) in a {@code @Caching} block adding
     * {@code @CacheEvict(allEntries = true)} entries for every
     * auxiliary region flagged active. Returns the input annotation
     * unchanged when no auxiliary region is active — keeps the common
     * case lean.
     *
     * @param  byIdAnnotation the inner annotation that targets the
     *                        by-id region.
     * @param  aux            the resolved auxiliary-region eviction
     *                        descriptor (exists / all / count).
     * @return                either the input annotation unchanged
     *                        or a {@code @Caching} wrapper that
     *                        adds region-wide eviction.
     */
    static AnnotationSpec wrapWithAuxEvictions(final AnnotationSpec byIdAnnotation, final AuxRegions aux) {

        if (!aux.any()) {

            return byIdAnnotation;
        }
        final AnnotationSpec.Builder caching = AnnotationSpec.builder(SpringCacheClassNames.CACHING);

        if (SpringCacheClassNames.CACHE_PUT.equals(byIdAnnotation.type)) {

            caching.addMember(PUT_MEMBER, "$L", byIdAnnotation);
        } else {

            caching.addMember(EVICT_MEMBER, "$L", byIdAnnotation);
        }
        return appendAuxEvictions(caching, aux).build();
    }

    /**
     * Builds a bulk-write eviction annotation that wipes every
     * active cache region. When no auxiliary region is active the
     * result is a plain {@code @CacheEvict(allEntries = true)} on
     * the by-id region; otherwise it is wrapped in a
     * {@code @Caching} block.
     *
     * @param  byIdRegion the by-id region name.
     * @param  aux        the resolved auxiliary-region eviction
     *                    descriptor (exists / all / count).
     * @return            the resolved eviction annotation.
     */
    static AnnotationSpec evictAllRegions(final String byIdRegion, final AuxRegions aux) {

        final AnnotationSpec byIdEvict = evictAllEntriesOn(byIdRegion);

        if (!aux.any()) {

            return byIdEvict;
        }
        final AnnotationSpec.Builder caching
            = AnnotationSpec.builder(SpringCacheClassNames.CACHING).addMember(EVICT_MEMBER, "$L", byIdEvict);
        return appendAuxEvictions(caching, aux).build();
    }

    private static
        AnnotationSpec.Builder appendAuxEvictions(final AnnotationSpec.Builder caching, final AuxRegions aux) {

        if (aux.existsActive()) {

            caching.addMember(EVICT_MEMBER, "$L", evictAllEntriesOn(aux.existsRegion()));
        }

        if (aux.allActive()) {

            caching.addMember(EVICT_MEMBER, "$L", evictAllEntriesOn(aux.allRegion()));
        }

        if (aux.countActive()) {

            caching.addMember(EVICT_MEMBER, "$L", evictAllEntriesOn(aux.countRegion()));
        }
        return caching;
    }

    /**
     * Descriptor bundling the auxiliary cache regions evicted
     * alongside the by-id region on every write. Each region carries
     * its name plus an {@code active} flag; an inactive region is
     * skipped. Bundling them keeps the factory's eviction helpers
     * under the framework's parameter-count cap on internal APIs.
     *
     * @param  existsRegion the exists-by-id region name.
     * @param  existsActive whether the exists region participates.
     * @param  allRegion    the bounded-list region name.
     * @param  allActive    whether the all-region participates.
     * @param  countRegion  the count region name.
     * @param  countActive  whether the count-region participates.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    record AuxRegions(
        String existsRegion, boolean existsActive, String allRegion, boolean allActive, String countRegion,
        boolean countActive) {

        /**
         * Returns whether any auxiliary region participates in
         * eviction.
         *
         * @return {@code true} when at least one region is active.
         */
        boolean any() {

            return existsActive || allActive || countActive;
        }
    }
}
