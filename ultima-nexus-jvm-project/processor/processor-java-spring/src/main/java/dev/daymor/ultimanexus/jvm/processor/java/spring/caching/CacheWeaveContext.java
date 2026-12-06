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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.JdkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * The resolved per-entity inputs every cache override is built from.
 *
 * <p>
 * Bundles the entity's types, its four cache-region names, and the flags deciding
 * which regions participate, so each override builder reads one value object rather
 * than re-deriving the same facts. Kept out of {@link ServiceCacheWeave} so that
 * class stays within its file-length ceiling and the region-naming rules have one
 * obvious home.
 * </p>
 *
 * {@snippet :
 *
 * CacheWeaveContext context = new CacheWeaveContext(metadata, cached, ops, surfaces);
 *
 * AnnotationSpec put = context.wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(context.byIdRegion, "#id"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CacheWeaveContext {

    /** Region-name suffix for the exists-by-id region. */
    private static final String EXISTS_REGION_SUFFIX = "-exists";

    /** Region-name suffix for the bounded-list region. */
    private static final String FIND_ALL_REGION_SUFFIX = "-all";

    /** Region-name suffix for the count region. */
    private static final String COUNT_REGION_SUFFIX = "-count";

    /** The {@code id} parameter name. */
    private static final String ID_PARAM = "id";

    /** The {@code model} parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The {@code ids} parameter name. */
    private static final String IDS_PARAM = "ids";

    /** The optimistic-lock precondition parameter name. */
    private static final String PRECONDITION_PARAM = "precondition";

    /** The {@code filter} parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** The {@code limits} parameter name. */
    private static final String LIMITS_PARAM = "limits";

    /** The domain entity type. */
    final ClassName domain;

    /** The generated JPA entity type (used by the L2 evict call). */
    final ClassName entityType;

    /** The boxed id type. */
    final TypeName boxedId;

    /** The by-id region name. */
    final String byIdRegion;

    /** The exists-by-id region name ({@code <prefix>-exists}). */
    final String existsRegion;

    /** The bounded-list region name ({@code <prefix>-all}). */
    final String allRegion;

    /** The count region name ({@code <prefix>-count}). */
    final String countRegion;

    /** Whether the find-all surface is filter-aware. */
    final boolean filterEnabled;

    /** The entity metadata, which decides the service interfaces a delegation names. */
    final EntityMetadata metadata;

    /** Whether the exists-by-id surface is cached on the generated service. */
    private final boolean existsExposed;

    /** Whether the entity exposes a find-all surface on the generated service. */
    private final boolean findAllExposed;

    /** Whether the count surface is exposed on the generated service. */
    private final boolean countEnabled;

    /** The resolved per-entity cache configuration. */
    private final CachedConfig cached;

    CacheWeaveContext(
        final EntityMetadata metadata, final CachedConfig cached, final CrudOperationSet ops,
        final ServiceCacheWeave.ReadSurfaceFlags surfaces) {

        this.metadata = metadata;
        this.domain = DomainTypes.domainOf(metadata);
        this.entityType = metadata.entityTypeName();
        this.boxedId = metadata.boxedIdType();
        this.cached = cached;
        this.filterEnabled = surfaces.filterEnabled();
        this.findAllExposed = ops.hasFindAll();
        this.countEnabled = surfaces.countEnabled();
        this.existsExposed = ops.hasExistsById();
        final String prefix = resolvePrefix(metadata, cached);
        this.byIdRegion = prefix;
        this.existsRegion = prefix + EXISTS_REGION_SUFFIX;
        this.allRegion = prefix + FIND_ALL_REGION_SUFFIX;
        this.countRegion = prefix + COUNT_REGION_SUFFIX;
    }

    /**
     * Whether the {@code findAll} region is active — i.e. the
     * entity exposes a find-all surface AND the
     * {@code @CacheOperations.findAll} per-op toggle is on.
     * Drives both the {@code findAll()} cache-emission decision
     * and the write-side eviction wrapping.
     *
     * @return whether the all-region should participate.
     */
    boolean findAllRegionActive() {

        return findAllExposed && cached.operations().findAll();
    }

    /**
     * Whether the {@code count} region is active — i.e. the
     * entity exposes a count surface AND the
     * {@code @CacheOperations.count} per-op toggle is on.
     *
     * @return whether the count-region should participate.
     */
    boolean countRegionActive() {

        return countEnabled && cached.operations().count();
    }

    /**
     * Whether the {@code exists} region is active — i.e. the
     * entity exposes an {@code existsById} surface AND the
     * {@code @CacheOperations.existsById} per-op toggle is on.
     * Drives both the {@code existsById()} cache-emission decision
     * and the write-side eviction wrapping. The exists region is
     * kept distinct from the by-id region so the cached
     * {@code boolean} flag never collides with the cached entity
     * under the shared {@code #id} key.
     *
     * @return whether the exists-region should participate.
     */
    boolean existsRegionActive() {

        return existsExposed && cached.operations().existsById();
    }

    /**
     * Convenience accessor: whether {@code sync = true} should
     * be emitted on this entity's {@code @Cacheable} reads.
     *
     * @return whether stampede protection is enabled.
     */
    boolean syncOnMiss() {

        return cached.stampedeProtection();
    }

    /**
     * Wraps a by-id cache annotation in a {@code @Caching}
     * block that also evicts the auxiliary regions when they
     * are active. Delegates to
     * {@link CacheAnnotationFactory#wrapWithAuxEvictions}.
     *
     * @param  byIdAnnotation the by-id annotation to wrap.
     * @return                the wrapped annotation, or the
     *                        input unchanged when no auxiliary
     *                        region is active.
     */
    AnnotationSpec wrapWithAuxEvictions(final AnnotationSpec byIdAnnotation) {

        return CacheAnnotationFactory.wrapWithAuxEvictions(byIdAnnotation, auxRegions());
    }

    /**
     * Builds the bulk-write eviction annotation that wipes
     * every active region in one shot.
     *
     * @return the eviction annotation.
     */
    AnnotationSpec evictAllRegions() {

        return CacheAnnotationFactory.evictAllRegions(byIdRegion, auxRegions());
    }

    /**
     * Bundles the auxiliary regions (exists / all / count) and
     * their active flags into the descriptor consumed by the
     * eviction helpers.
     *
     * @return the auxiliary-region eviction descriptor.
     */
    private CacheAnnotationFactory.AuxRegions auxRegions() {

        return new CacheAnnotationFactory.AuxRegions(existsRegion, existsRegionActive(), allRegion,
            findAllRegionActive(), countRegion, countRegionActive());
    }

    private static String resolvePrefix(final EntityMetadata metadata, final CachedConfig cached) {

        if (!cached.regionPrefix().isBlank()) {

            return cached.regionPrefix();
        }
        return NamingConventions.toSnakeCase(metadata.entitySimpleName());
    }

    ParameterSpec idParam() {

        return ParameterSpec.builder(boxedId, ID_PARAM, Modifier.FINAL).build();
    }

    ParameterSpec modelParam() {

        return ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build();
    }

    ParameterSpec preconditionParam() {

        return ParameterSpec
            .builder(ParameterizedTypeName.get(JdkClassNames.PREDICATE, SpringClassNames.VERSION_SNAPSHOT),
                PRECONDITION_PARAM, Modifier.FINAL)
            .build();
    }

    ParameterSpec idsParam() {

        return ParameterSpec
            .builder(ParameterizedTypeName.get(ClassName.get(List.class), boxedId), IDS_PARAM, Modifier.FINAL)
            .build();
    }

    ParameterSpec filterParam() {

        return ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM, Modifier.FINAL).build();
    }

    ParameterSpec limitsParam() {

        return ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM, Modifier.FINAL).build();
    }

    ParameterizedTypeName bulkRequestOf(final TypeName payload) {

        return ParameterizedTypeName.get(SpringClassNames.BULK_REQUEST, payload);
    }
}
