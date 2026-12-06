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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * String-based {@link ClassName} constants for Spring Cache
 * annotations referenced by the framework's code generators.
 *
 * <p>
 * Kept in a sibling helper of {@link SpringClassNames} so the
 * generator-side dependency surface on Spring Cache stays narrow
 * and self-documenting, and so the broader {@code SpringClassNames}
 * catalog does not grow past its 1000-line file-length cap. The
 * single package these constants point at lives below as
 * {@link Packages#SPRING_CACHE_ANNOTATION}.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec.builder(SpringCacheClassNames.CACHEABLE)
 *     .addMember("cacheNames", "$S", "company")
 *     .addMember("sync", "$L", true)
 *     .build();
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringClassNames
 * @see    ServiceCacheWeave
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringCacheClassNames {

    /** {@code @Cacheable} — marks a method's result as cacheable. */
    public static final ClassName CACHEABLE = ClassName.get(Packages.SPRING_CACHE_ANNOTATION, "Cacheable");

    /** {@code @CachePut} — always invokes the method and stores the result. */
    public static final ClassName CACHE_PUT = ClassName.get(Packages.SPRING_CACHE_ANNOTATION, "CachePut");

    /** {@code @CacheEvict} — removes entries from a cache region. */
    public static final ClassName CACHE_EVICT = ClassName.get(Packages.SPRING_CACHE_ANNOTATION, "CacheEvict");

    /** {@code @Caching} — groups multiple cache operations on a single method. */
    public static final ClassName CACHING = ClassName.get(Packages.SPRING_CACHE_ANNOTATION, "Caching");

    /** {@code CacheManager} — the application's cache manager, which a guarded payload read asks for its region. */
    public static final ClassName CACHE_MANAGER = ClassName.get("org.springframework.cache", "CacheManager");

    /** The framework's guarded payload cache: the payload of a row whose access was decided live. */
    public static final ClassName GUARDED_PAYLOAD_CACHE
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.cache", "GuardedPayloadCache");

    private SpringCacheClassNames() {

        // Not instantiable
    }

    /**
     * Package name constants used by the outer class fields. Nested
     * to mirror the {@code SpringClassNames.Packages} convention and
     * to avoid checkstyle {@code DeclarationOrder} conflicts.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Spring Cache annotation package. */
        static final String SPRING_CACHE_ANNOTATION = "org.springframework.cache.annotation";

        private Packages() {

            // Not instantiable
        }
    }
}
