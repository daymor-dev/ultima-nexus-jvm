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

package dev.daymor.ultimanexus.jvm.processor.common.caching;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.annotation.CacheTier;
import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves a {@link CachedConfig} from the {@code @Cached}
 * annotation on a CRUD-enabled source type.
 *
 * <p>
 * Returns {@link CachedConfig#disabled()} when the annotation is
 * absent. When present, the resolver reads every attribute
 * (including the nested
 * {@code @CacheOperations} sub-annotation) and produces a fully
 * resolved {@link CachedConfig} the entity / service generators
 * consult directly.
 * </p>
 *
 * <p>
 * Unknown attributes are tolerated for forward compatibility — a
 * future {@code @Cached} attribute added in a newer release does not
 * make older processor builds fail.
 * </p>
 *
 * {@snippet :
 * CachedConfig config = CachedConfigResolver.resolve(typeElement);
 *
 * if (config.emitsJpaAnnotations()) {
 *
 *     // emit @org.hibernate.annotations.Cache on the entity
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CachedConfig
 * @see    dev.daymor.ultimanexus.jvm.annotation.Cached
 * @since  0.9.0
 */
public final class CachedConfigResolver {

    /** The {@code @Cached} annotation FQN. */
    private static final String CACHED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Cached";

    /** {@code ttl} attribute name. */
    private static final String TTL_ATTR = "ttl";

    /** {@code regionPrefix} attribute name. */
    private static final String REGION_PREFIX_ATTR = "regionPrefix";

    /** {@code jpa} attribute name. */
    private static final String JPA_ATTR = "jpa";

    /** {@code service} attribute name. */
    private static final String SERVICE_ATTR = "service";

    /** {@code operations} attribute name. */
    private static final String OPERATIONS_ATTR = "operations";

    /** {@code stampedeProtection} attribute name. */
    private static final String STAMPEDE_PROTECTION_ATTR = "stampedeProtection";

    /** {@code cacheNulls} attribute name. */
    private static final String CACHE_NULLS_ATTR = "cacheNulls";

    /** {@code httpCacheControl} attribute name. */
    private static final String HTTP_CACHE_CONTROL_ATTR = "httpCacheControl";

    /** {@code findById} per-op attribute name. */
    private static final String OP_FIND_BY_ID = "findById";

    /** {@code findAll} per-op attribute name. */
    private static final String OP_FIND_ALL = "findAll";

    /** {@code existsById} per-op attribute name. */
    private static final String OP_EXISTS_BY_ID = "existsById";

    /** {@code aggregate} per-op attribute name. */
    private static final String OP_AGGREGATE = "aggregate";

    /** {@code count} per-op attribute name. */
    private static final String OP_COUNT = "count";

    /** Default value of {@code @Cached.stampedeProtection()}. */
    private static final boolean DEFAULT_STAMPEDE = true;

    /** Default value of {@code @Cached.cacheNulls()}. */
    private static final boolean DEFAULT_CACHE_NULLS = true;

    /** Default value of {@code @Cached.httpCacheControl()}. */
    private static final HttpCachePolicy DEFAULT_HTTP_CACHE_POLICY = HttpCachePolicy.AUTO;

    private CachedConfigResolver() {

        // Not instantiable
    }

    /**
     * Resolves the cache configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * CachedConfig config = CachedConfigResolver.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved {@link CachedConfig} — never
     *                    {@code null}.
     */
    public static CachedConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> cached = sourceType.annotation(CACHED_FQN);

        if (cached.isEmpty()) {

            return CachedConfig.disabled();
        }
        final SourceAnnotation annotation = cached.get();
        final CacheTier jpa = tier(annotation.enumValue(JPA_ATTR));
        final CacheTier service = tier(annotation.enumValue(SERVICE_ATTR));
        final CachedBehaviour behaviour
            = new CachedBehaviour(annotation.booleanValue(STAMPEDE_PROTECTION_ATTR).orElse(DEFAULT_STAMPEDE),
                annotation.booleanValue(CACHE_NULLS_ATTR).orElse(DEFAULT_CACHE_NULLS),
                httpPolicy(annotation.enumValue(HTTP_CACHE_CONTROL_ATTR)));
        return new CachedConfig(true, annotation.stringValue(TTL_ATTR).orElse(""),
            annotation.stringValue(REGION_PREFIX_ATTR).orElse(""), jpa == CacheTier.ON, service == CacheTier.ON,
            operations(annotation.annotationValue(OPERATIONS_ATTR)), behaviour);
    }

    private static CacheTier tier(final Optional<String> constant) {

        if (constant.isEmpty()) {

            return CacheTier.ON;
        }

        try {

            return CacheTier.valueOf(constant.get());
        } catch (final IllegalArgumentException ignored) {

            return CacheTier.ON;
        }
    }

    private static HttpCachePolicy httpPolicy(final Optional<String> constant) {

        if (constant.isEmpty()) {

            return DEFAULT_HTTP_CACHE_POLICY;
        }

        try {

            return HttpCachePolicy.valueOf(constant.get());
        } catch (final IllegalArgumentException ignored) {

            return DEFAULT_HTTP_CACHE_POLICY;
        }
    }

    private static CacheOperationsConfig operations(final Optional<SourceAnnotation> nested) {

        if (nested.isEmpty()) {

            return CacheOperationsConfig.all();
        }
        final SourceAnnotation operations = nested.get();
        return new CacheOperationsConfig(operationEnabled(operations, OP_FIND_BY_ID),
            operationEnabled(operations, OP_FIND_ALL), operationEnabled(operations, OP_EXISTS_BY_ID),
            operationEnabled(operations, OP_AGGREGATE), operationEnabled(operations, OP_COUNT));
    }

    private static boolean operationEnabled(final SourceAnnotation operations, final String attribute) {

        return tier(operations.enumValue(attribute)) == CacheTier.ON;
    }
}
