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

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.CompareAndSetSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.JdkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.WriteSeam;

/**
 * Codegen helper that emits delegating CRUD overrides annotated
 * with Spring Cache's caching annotations on the generated
 * service when the entity carries
 * {@code @Cached(service = ON)} (the default).
 *
 * <p>
 * An {@code @OwnedBy} or {@code @TenantScoped} entity never gets these overrides. Its rows are narrowed
 * to the caller or to the current tenant by the persistence layer, below the service, while every key
 * here is the id alone or the empty key, so a cached row, list or count would be served to callers or
 * tenants the persistence layer would refuse.
 * </p>
 *
 * <p>
 * Spring's cache interceptor binds to concrete methods on the
 * proxied bean, not to {@code default} methods declared on a
 * framework {@code Service*} super-interface. Re-declaring each
 * cache-eligible CRUD operation as an override on the generated
 * (concrete) service class moves the join point onto a method
 * Spring's proxy can intercept, so the cache annotation actually
 * fires. The emitted override delegates straight to the
 * super-interface default and carries the cache annotation as a
 * method-level decoration; control flow is unchanged.
 * </p>
 *
 * <p>
 * Three cache regions back the emitted overrides: the by-id
 * region (default name {@code <entity>}), the bounded-list region
 * (default name {@code <entity>-all}), and the count region
 * (default name {@code <entity>-count}). The
 * {@code regionPrefix} attribute on {@code @Cached} overrides the
 * common stem of all three. Each per-operation toggle in
 * {@link CacheOperationsConfig} suppresses that operation's
 * {@code @Cacheable} emission and the corresponding write-side
 * {@code @CacheEvict(allEntries = true)} on the impacted region.
 * </p>
 *
 * <p>
 * Eviction matrix:
 * </p>
 * <ul>
 * <li>{@code findById} / {@code existsById} →
 * {@code @Cacheable} on the by-id region keyed by {@code #id},
 * with {@code sync = true} when stampede protection is enabled.</li>
 * <li>No-arg {@code findAll()} (the bounded
 * {@code dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable#findAll()
 * ListReadable.findAll()} capped at
 * {@code ListReadable.DEFAULT_PAGE_CAP} rows) →
 * {@code @Cacheable} on the all-region keyed by Spring's
 * {@code SimpleKey.EMPTY}. The parameter-bound {@code findAll(query)}
 * shape is NOT cached — its filter / page / sort cardinality
 * would thrash any cache.</li>
 * <li>No-arg {@code count()} →
 * {@code @Cacheable} on the count-region keyed by
 * {@code SimpleKey.EMPTY}. The parameter-bound
 * {@code countFiltered(filter)} shape is NOT cached for the same
 * reason as {@code findAll(query)}.</li>
 * <li>{@code save} → {@code @Caching} grouping a
 * {@code @CachePut} (by-id region keyed by {@code #result.id})
 * with {@code @CacheEvict(allEntries = true)} on the all-region
 * and count-region.</li>
 * <li>{@code saveVersioned} → the same shape, keyed by
 * {@code #result.body.id}: the saved entity is the body of the
 * returned {@code VersionedResult}. An entity whose controller asks
 * for a freshness snapshot only ever calls this form, so it needs its
 * own override to be cached at all.</li>
 * <li>{@code updateById} (with and without a precondition) /
 * {@code applyPatchById} → same shape as {@code save} but with
 * {@code #id} as the {@code @CachePut} key. {@code updateByIdVersioned}
 * returns a {@code VersionedResult}, which is not the payload the region
 * holds, so it evicts the entry by {@code #id} instead.</li>
 * <li>{@code updateByIdIf} (the compare-and-set write) →
 * {@code @CacheEvict} on the by-id region keyed by {@code #id} with
 * the same all-region and count-region evictions: whether the row was
 * written is only known from the result, so the entry is dropped
 * rather than replaced.</li>
 * <li>{@code deleteById} → {@code @Caching} grouping
 * {@code @CacheEvict} on the by-id region keyed by {@code #id}
 * with {@code @CacheEvict(allEntries = true)} on the all-region
 * and count-region.</li>
 * <li>{@code saveAll} / {@code updateAll} / {@code patchAll} /
 * {@code deleteAllById} → {@code @CacheEvict(allEntries = true)}
 * across every active region.</li>
 * <li>{@code *Filtered} bulk writes → same plus the explicit JPA
 * L2 evict when {@code @Cached.jpa = ON}.</li>
 * </ul>
 *
 * <p>
 * The weave records each overridden method name in
 * {@link #overriddenMethods()} so {@code ServiceObservedWeave}
 * can skip emitting a duplicate override — Micrometer's
 * {@code @target}-based aspect intercepts every public method on
 * the proxy regardless of where it is declared, so the cache
 * weave's override is sufficient for both interceptors.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.TooManyMethods")
public final class ServiceCacheWeave {

    /** Field name for the injected {@code EntityManager} (filtered + L2 path only). */
    public static final String ENTITY_MANAGER_FIELD = "entityManager";

    /** Delegation statement template for value-returning overrides. */
    private static final String RETURN_TEMPLATE = "return $T.super.$N($L)";

    /** Delegation statement template for void overrides. */
    private static final String VOID_TEMPLATE = "$T.super.$N($L)";

    /** SpEL expression keying by the inbound {@code id} parameter. */
    private static final String SPEL_ID = "#id";

    /**
     * Cache key for a versioned save: the saved entity is the {@code body} of the returned
     * {@code VersionedResult}, so the key walks one level deeper than {@link #SPEL_RESULT_ID}.
     */
    private static final String SPEL_RESULT_BODY_ID = "#result.body.id";

    /**
     * SpEL expression keying by the result entity's identifier. Uses the JavaBean property
     * accessor ({@code id}) so SpEL resolves it via Spring's PropertyAccessor against the
     * generated entity's Lombok-emitted {@code getId()} method. The framework's spec records
     * are converted to JPA entities (not records) at codegen time, so the record-style
     * {@code id()} accessor is not available on the returned object.
     */
    private static final String SPEL_RESULT_ID = "#result.id";

    /** The {@code id} parameter name. */
    private static final String ID_PARAM = "id";

    /** The {@code model} parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The {@code patch} parameter name. */
    private static final String PATCH_PARAM = "patch";

    /** Delegation arguments of the update override. */
    private static final String UPDATE_ARGS = "id, model";

    /** Delegation arguments of the versioned update override. */
    private static final String UPDATE_VERSIONED_ARGS = "id, model, precondition";

    /** Delegation arguments for the compare-and-set override. */
    private static final String CONDITIONAL_UPDATE_ARGS
        = ID_PARAM + ", " + CompareAndSetSurface.EXPECTED_PARAM + ", " + MODEL_PARAM;

    /** Delegation arguments for the field-selecting compare-and-set override. */
    private static final String FIELDS_UPDATE_ARGS = CONDITIONAL_UPDATE_ARGS + ", " + CompareAndSetSurface.FIELDS_PARAM;

    /** Method name constant: {@code findById}. */
    private static final String FIND_BY_ID = "findById";

    /** Method name constant: {@code existsById}. */
    private static final String EXISTS_BY_ID = "existsById";

    /** Method name constant: {@code findAll}. */
    private static final String FIND_ALL = "findAll";

    /** Method name constant: {@code count}. */
    private static final String COUNT = "count";

    /** Region-name suffix for the bounded-list region. */
    private static final String FIND_ALL_REGION_SUFFIX = "-all";

    /** Region-name suffix for the count region. */
    private static final String COUNT_REGION_SUFFIX = "-count";

    /** Region-name suffix for the exists-by-id region. */
    private static final String EXISTS_REGION_SUFFIX = "-exists";

    /**
     * Spring SpEL expression that resolves to
     * {@code org.springframework.cache.interceptor.SimpleKey#EMPTY}
     * — the canonical key for no-arg cached methods.
     */
    private static final String SPEL_EMPTY_KEY = "T(org.springframework.cache.interceptor.SimpleKey).EMPTY";

    /** Method name constant: {@code save}. */
    private static final String SAVE = "save";

    /** Method name constant: {@code updateById}. */
    private static final String UPDATE_BY_ID = "updateById";

    /** Method name constant: {@code applyPatchById}. */
    private static final String APPLY_PATCH_BY_ID = "applyPatchById";

    /** Method name constant: {@code deleteById}. */
    private static final String DELETE_BY_ID = "deleteById";

    /** Method name constant: {@code saveAll}. */
    private static final String SAVE_ALL = "saveAll";

    /** Method name constant: {@code updateAll}. */
    private static final String UPDATE_ALL = "updateAll";

    /** Method name constant: {@code patchAll}. */
    private static final String PATCH_ALL = "patchAll";

    /** Method name constant: {@code deleteAllById}. */
    private static final String DELETE_ALL_BY_ID = "deleteAllById";

    /** Method name constant: {@code updateAllFiltered}. */
    private static final String UPDATE_ALL_FILTERED = "updateAllFiltered";

    /** Method name constant: {@code patchAllFiltered}. */
    private static final String PATCH_ALL_FILTERED = "patchAllFiltered";

    /** Method name constant: {@code deleteAllFiltered}. */
    private static final String DELETE_ALL_FILTERED = "deleteAllFiltered";

    /** Argument name for the {@code request} parameter (bulk save / update / patch). */
    private static final String REQUEST_PARAM = "request";

    /** Argument name for the {@code targetIds} parameter ({@code patchAll}). */
    private static final String TARGET_IDS_PARAM = "targetIds";

    /** Argument name for the {@code ids} parameter ({@code deleteAllById}). */
    private static final String IDS_PARAM = "ids";

    /** Argument name for the {@code template} parameter ({@code updateAllFiltered}). */
    private static final String TEMPLATE_PARAM = "template";

    /** Argument name for the {@code filter} parameter ({@code *Filtered}). */
    private static final String FILTER_PARAM = "filter";

    /** Argument name for the {@code limits} parameter (bulk + filtered). */
    private static final String LIMITS_PARAM = "limits";

    /** Argument name for the {@code result} local in filtered overrides that capture super-call return. */
    private static final String RESULT_LOCAL = "result";

    /** The set of method names this weave overrode (empty when the weave was a no-op). */
    private final Set<String> overridden = new LinkedHashSet<>();

    /** {@code true} when the weave needs an {@code EntityManager} field on the service. */
    private boolean entityManagerRequired;

    /**
     * Emits the cache-annotated delegating CRUD overrides on the
     * generated service builder when the entity carries
     * {@code @Cached(service = ON)} (default). A no-op otherwise.
     *
     * <p>
     * Gates each emission on both the CRUD surface
     * ({@link CrudOperationSet}) and the per-operation toggle from
     * {@link CacheOperationsConfig}. The
     * {@code @CacheOperations.findAll()} /
     * {@code @CacheOperations.count()} toggles drive emission of
     * the no-arg {@code findAll()} (bounded
     * {@code dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable#findAll()})
     * and no-arg {@code count()} caches respectively;
     * parameter-bound {@code findAll(query)} /
     * {@code countFiltered(filter)} remain uncached intentionally
     * — their cache-key cardinality would thrash any cache.
     * </p>
     *
     * @param builder    the service class builder.
     * @param metadata   the entity metadata.
     * @param ops        the resolved CRUD operation set.
     * @param bulkConfig the resolved bulk configuration (drives
     *                   the bulk + filtered eviction emissions).
     * @param surfaces   the resolved read-surface flags (drives
     *                   which {@code Service*} super-interface owns
     *                   the {@code findAll} default and whether the
     *                   no-arg {@code count()} cache is emitted).
     */
    public void addCacheOverridesIfNeeded(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final BulkConfig bulkConfig, final ReadSurfaceFlags surfaces) {

        addCacheOverridesIfNeeded(builder, metadata, ops, bulkConfig, surfaces, Set.of());
    }

    /**
     * Emits the cache-annotated CRUD overrides, skipping any method
     * name already overridden by an earlier weave (e.g. the event
     * weave, which carries the cache annotation itself for the methods
     * it owns).
     *
     * @param builder           the service class builder.
     * @param metadata          the entity metadata.
     * @param ops               the resolved CRUD operation set.
     * @param bulkConfig        the resolved bulk configuration.
     * @param surfaces          the resolved read-surface flags.
     * @param alreadyOverridden method names an earlier weave already
     *                          emitted overrides for.
     */
    public void addCacheOverridesIfNeeded(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final BulkConfig bulkConfig, final ReadSurfaceFlags surfaces, final Set<String> alreadyOverridden) {

        final CachedConfig cached = metadata.dtoContext().cachedConfig();

        if (!weavesServiceCache(metadata)) {

            return;
        }
        final CacheWeaveContext context = new CacheWeaveContext(metadata, cached, ops, surfaces);

        if (metadata.requestScopedRows()) {

            GuardedReadWeave.addFindByIdOverride(builder, ops, context, cached.operations(), overridden);
        } else {

            addReadOverrides(builder, ops, context, cached.operations());
        }
        addWriteOverrides(builder, ops, context, alreadyOverridden);
        addBulkEvictOverrides(builder, context, bulkConfig);
        addFilteredEvictOverrides(builder, context, bulkConfig, cached);
    }

    /**
     * Returns the cache annotation the cache weave would emit on the
     * given write method, or {@code null} when the entity is not
     * service-cached. Lets the event weave carry the cache annotation
     * onto its own override so a single method preserves both caching
     * and event publishing.
     *
     * @param  metadata the entity metadata.
     * @param  ops      the resolved CRUD operation set.
     * @param  surfaces the resolved read-surface flags.
     * @param  method   the write method name (save / updateById /
     *                  deleteById).
     * @return          the cache annotation, or {@code null}.
     */
    public static @Nullable AnnotationSpec writeCacheAnnotation(
        final EntityMetadata metadata, final CrudOperationSet ops, final ReadSurfaceFlags surfaces,
        final String method) {

        final CachedConfig cached = metadata.dtoContext().cachedConfig();

        if (!weavesServiceCache(metadata)) {

            return null;
        }
        final CacheWeaveContext context = new CacheWeaveContext(metadata, cached, ops, surfaces);

        return switch (method) {

            case SAVE
                -> context.wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(context.byIdRegion, SPEL_RESULT_ID));
            case WriteSeam.SAVE -> context
                .wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(context.byIdRegion, SPEL_RESULT_BODY_ID));
            case UPDATE_BY_ID
                -> context.wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(context.byIdRegion, SPEL_ID));
            case WriteSeam.UPDATE_BY_ID, DELETE_BY_ID, CompareAndSetSurface.METHOD, CompareAndSetSurface.FIELDS_METHOD
                -> context.wrapWithAuxEvictions(CacheAnnotationFactory.evictByKey(context.byIdRegion, SPEL_ID));
            default -> null;
        };
    }

    /**
     * Returns whether the entity's service carries the service-tier cache: the tier is on. The rows of an
     * {@code @OwnedBy} or {@code @TenantScoped} entity are cached as payloads behind a live access check, never by
     * the id alone (see {@link #addGuardedReadOverride}), so every path that generates a service (the layer
     * processors, the Kotlin front end) emits the same cache.
     *
     * @param  metadata the entity metadata.
     * @return          whether the cache overrides and annotations are emitted.
     */
    private static boolean weavesServiceCache(final EntityMetadata metadata) {

        return metadata.dtoContext().cachedConfig().emitsServiceAnnotations();
    }

    private void addReadOverrides(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final CacheWeaveContext context,
        final CacheOperationsConfig operations) {

        if (ops.hasFindById() && operations.findById()) {

            builder.addMethod(buildFindByIdOverride(context));
            overridden.add(FIND_BY_ID);
        }

        if (ops.hasExistsById() && operations.existsById()) {

            builder.addMethod(buildExistsByIdOverride(context));
            overridden.add(EXISTS_BY_ID);
        }

        if (context.findAllRegionActive()) {

            builder.addMethod(buildFindAllOverride(context));
            overridden.add(FIND_ALL);
        }

        if (context.countRegionActive()) {

            builder.addMethod(buildCountOverride(context));
            overridden.add(COUNT);
        }
    }

    private void addWriteOverrides(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final CacheWeaveContext context,
        final Set<String> alreadyOverridden) {

        final List<WriteOverride> writes
            = List.of(new WriteOverride(ops.hasSave(), SAVE, ServiceCacheWeave::buildSaveOverride),
                new WriteOverride(ops.hasSave(), WriteSeam.SAVE, ServiceCacheWeave::buildSaveVersionedOverride),
                new WriteOverride(ops.hasUpdateById(), UPDATE_BY_ID, ServiceCacheWeave::buildUpdateByIdOverride),
                new WriteOverride(ops.hasUpdateById(), UPDATE_BY_ID,
                    ctx -> buildUpdateByIdWithPreconditionOverride(ctx, UPDATE_BY_ID, ctx.domain,
                        ctx.wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(ctx.byIdRegion, SPEL_ID)))),
                new WriteOverride(ops.hasUpdateById(), WriteSeam.UPDATE_BY_ID,
                    ctx -> buildUpdateByIdWithPreconditionOverride(ctx, WriteSeam.UPDATE_BY_ID,
                        WriteSeam.versionedResultOf(ctx.domain),
                        ctx.wrapWithAuxEvictions(CacheAnnotationFactory.evictByKey(ctx.byIdRegion, SPEL_ID)))),
                new WriteOverride(ops.hasPatchById(), APPLY_PATCH_BY_ID, ServiceCacheWeave::buildPatchByIdOverride),
                new WriteOverride(ops.hasDeleteById(), DELETE_BY_ID, ServiceCacheWeave::buildDeleteByIdOverride),
                new WriteOverride(CompareAndSetSurface.offeredBy(context.metadata), CompareAndSetSurface.METHOD,
                    ServiceCacheWeave::buildConditionalUpdateOverride),
                new WriteOverride(CompareAndSetSurface.offeredBy(context.metadata), CompareAndSetSurface.FIELDS_METHOD,
                    ServiceCacheWeave::buildFieldsUpdateOverride));

        for (final WriteOverride write: writes) {

            if (write.exposed() && !alreadyOverridden.contains(write.method())) {

                builder.addMethod(write.factory().apply(context));
                overridden.add(write.method());
            }
        }
    }

    /**
     * Returns the set of method names this weave emitted as
     * overrides. {@code ServiceObservedWeave} consults this set to
     * avoid duplicating overrides for methods the cache weave
     * already covered — Micrometer's {@code @target}-based aspect
     * matches on the cache weave's overrides without any further
     * weaving.
     *
     * @return an unmodifiable view of the overridden method names
     *         (insertion-ordered, empty when the weave was a
     *         no-op), never {@code null}.
     */
    public Set<String> overriddenMethods() {

        return Collections.unmodifiableSet(overridden);
    }

    private static MethodSpec buildFindByIdOverride(final CacheWeaveContext context) {

        return MethodSpec.methodBuilder(FIND_BY_ID)
            .addAnnotation(Override.class)
            .addAnnotation(CacheAnnotationFactory.cacheable(context.byIdRegion, SPEL_ID, context.syncOnMiss()))
            .addModifiers(Modifier.PUBLIC)
            .returns(context.domain)
            .addParameter(context.idParam())
            .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_FIND_BY_ID, FIND_BY_ID, ID_PARAM)
            .build();
    }

    private static MethodSpec buildExistsByIdOverride(final CacheWeaveContext context) {

        return MethodSpec.methodBuilder(EXISTS_BY_ID)
            .addAnnotation(Override.class)
            .addAnnotation(CacheAnnotationFactory.cacheable(context.existsRegion, SPEL_ID, context.syncOnMiss()))
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.BOOLEAN)
            .addParameter(context.idParam())
            .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_EXISTS_BY_ID, EXISTS_BY_ID, ID_PARAM)
            .build();
    }

    private static MethodSpec buildFindAllOverride(final CacheWeaveContext context) {

        final ClassName findAllIface;

        if (context.filterEnabled) {

            findAllIface = SpringClassNames.SERVICE_FIND_ALL_FILTERED;
        } else {

            findAllIface = SpringClassNames.SERVICE_FIND_ALL;
        }
        return MethodSpec.methodBuilder(FIND_ALL)
            .addAnnotation(Override.class)
            .addAnnotation(CacheAnnotationFactory.cacheable(context.allRegion, SPEL_EMPTY_KEY, context.syncOnMiss()))
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), context.domain))
            .addStatement(RETURN_TEMPLATE, findAllIface, FIND_ALL, "")
            .build();
    }

    private static MethodSpec buildCountOverride(final CacheWeaveContext context) {

        return MethodSpec.methodBuilder(COUNT)
            .addAnnotation(Override.class)
            .addAnnotation(CacheAnnotationFactory.cacheable(context.countRegion, SPEL_EMPTY_KEY, context.syncOnMiss()))
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.LONG)
            .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_COUNT_FILTERED, COUNT, "")
            .build();
    }

    private static MethodSpec buildSaveOverride(final CacheWeaveContext context) {

        return MethodSpec.methodBuilder(SAVE)
            .addAnnotation(Override.class)
            .addAnnotation(
                context.wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(context.byIdRegion, SPEL_RESULT_ID)))
            .addModifiers(Modifier.PUBLIC)
            .returns(context.domain)
            .addParameter(context.modelParam())
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_SAVE), SAVE, MODEL_PARAM)
            .build();
    }

    private static MethodSpec buildSaveVersionedOverride(final CacheWeaveContext context) {

        return MethodSpec.methodBuilder(WriteSeam.SAVE)
            .addAnnotation(Override.class)
            .addAnnotation(
                context.wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(context.byIdRegion, SPEL_RESULT_BODY_ID)))
            .addModifiers(Modifier.PUBLIC)
            .returns(WriteSeam.versionedResultOf(context.domain))
            .addParameter(context.modelParam())
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_SAVE), WriteSeam.SAVE,
                MODEL_PARAM)
            .build();
    }

    // The versioned replace answers a VersionedResult, which is no payload of the region: it evicts the entry. The
    // replace with a precondition is the form every controller calls, and its default reaches the versioned one through
    // the service itself, which no cache proxy sees, so it carries the cache annotation itself.
    private static MethodSpec buildUpdateByIdWithPreconditionOverride(
        final CacheWeaveContext context, final String method, final TypeName returns, final AnnotationSpec cache) {

        return MethodSpec.methodBuilder(method)
            .addAnnotation(Override.class)
            .addAnnotation(cache)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns)
            .addParameter(context.idParam())
            .addParameter(context.modelParam())
            .addParameter(context.preconditionParam())
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_UPDATE_BY_ID), method,
                UPDATE_VERSIONED_ARGS)
            .build();
    }

    private static MethodSpec buildUpdateByIdOverride(final CacheWeaveContext context) {

        return MethodSpec.methodBuilder(UPDATE_BY_ID)
            .addAnnotation(Override.class)
            .addAnnotation(context.wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(context.byIdRegion, SPEL_ID)))
            .addModifiers(Modifier.PUBLIC)
            .returns(context.domain)
            .addParameter(context.idParam())
            .addParameter(context.modelParam())
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_UPDATE_BY_ID), UPDATE_BY_ID,
                UPDATE_ARGS)
            .build();
    }

    private static MethodSpec buildPatchByIdOverride(final CacheWeaveContext context) {

        final AnnotationSpec putOrCaching
            = context.wrapWithAuxEvictions(CacheAnnotationFactory.cachePut(context.byIdRegion, SPEL_ID));
        final ParameterSpec patch = ParameterSpec.builder(SpringClassNames.PATCH, PATCH_PARAM, Modifier.FINAL).build();
        final ParameterSpec applier
            = ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, context.domain), "applier",
                    Modifier.FINAL)
                .build();
        final ParameterSpec precondition = ParameterSpec
            .builder(ParameterizedTypeName.get(JdkClassNames.PREDICATE, SpringClassNames.VERSION_SNAPSHOT),
                "precondition", Modifier.FINAL)
            .build();
        return MethodSpec.methodBuilder(APPLY_PATCH_BY_ID)
            .addAnnotation(Override.class)
            .addAnnotation(putOrCaching)
            .addModifiers(Modifier.PUBLIC)
            .returns(context.domain)
            .addParameter(context.idParam())
            .addParameter(patch)
            .addParameter(applier)
            .addParameter(precondition)
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_PATCH_BY_ID), APPLY_PATCH_BY_ID,
                "id, patch, applier, precondition")
            .build();
    }

    private static MethodSpec buildConditionalUpdateOverride(final CacheWeaveContext context) {

        return MethodSpec.methodBuilder(CompareAndSetSurface.METHOD)
            .addAnnotation(Override.class)
            .addAnnotation(context.wrapWithAuxEvictions(CacheAnnotationFactory.evictByKey(context.byIdRegion, SPEL_ID)))
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, context.domain))
            .addParameter(context.idParam())
            .addParameter(ParameterSpec
                .builder(SpringClassNames.FILTER_REQUEST, CompareAndSetSurface.EXPECTED_PARAM, Modifier.FINAL)
                .build())
            .addParameter(context.modelParam())
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_UPDATE_BY_ID_IF),
                CompareAndSetSurface.METHOD, CONDITIONAL_UPDATE_ARGS)
            .build();
    }

    private static MethodSpec buildFieldsUpdateOverride(final CacheWeaveContext context) {

        return MethodSpec.methodBuilder(CompareAndSetSurface.FIELDS_METHOD)
            .addAnnotation(Override.class)
            .addAnnotation(context.wrapWithAuxEvictions(CacheAnnotationFactory.evictByKey(context.byIdRegion, SPEL_ID)))
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, context.domain))
            .addParameter(context.idParam())
            .addParameter(ParameterSpec
                .builder(SpringClassNames.FILTER_REQUEST, CompareAndSetSurface.EXPECTED_PARAM, Modifier.FINAL)
                .build())
            .addParameter(context.modelParam())
            .addParameter(
                ParameterSpec
                    .builder(ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class)),
                        CompareAndSetSurface.FIELDS_PARAM, Modifier.FINAL)
                    .build())
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_UPDATE_BY_ID_IF),
                CompareAndSetSurface.FIELDS_METHOD, FIELDS_UPDATE_ARGS)
            .build();
    }

    private static MethodSpec buildDeleteByIdOverride(final CacheWeaveContext context) {

        final AnnotationSpec byIdEvict = CacheAnnotationFactory.evictByKey(context.byIdRegion, SPEL_ID);
        return MethodSpec.methodBuilder(DELETE_BY_ID)
            .addAnnotation(Override.class)
            .addAnnotation(context.wrapWithAuxEvictions(byIdEvict))
            .addModifiers(Modifier.PUBLIC)
            .addParameter(context.idParam())
            .addStatement(VOID_TEMPLATE, SpringClassNames.SERVICE_DELETE_BY_ID, DELETE_BY_ID, ID_PARAM)
            .build();
    }

    private void addBulkEvictOverrides(
        final TypeSpec.Builder builder, final CacheWeaveContext context, final BulkConfig bulkConfig) {

        final ParameterizedTypeName resultOfDomain
            = ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, context.domain);
        final ParameterizedTypeName resultOfId
            = ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, context.boxedId);

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addMethod(buildBulkRequestOverride(SAVE_ALL, context, resultOfDomain,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_SAVE_ALL), context.domain));
            overridden.add(SAVE_ALL);
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder.addMethod(buildBulkRequestOverride(UPDATE_ALL, context, resultOfDomain,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_UPDATE_ALL), context.domain));
            overridden.add(UPDATE_ALL);
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            builder.addMethod(buildDeleteAllByIdOverride(context, resultOfId));
            overridden.add(DELETE_ALL_BY_ID);
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            builder.addMethod(buildPatchAllOverride(context, resultOfDomain));
            overridden.add(PATCH_ALL);
        }
    }

    private void addFilteredEvictOverrides(
        final TypeSpec.Builder builder, final CacheWeaveContext context, final BulkConfig bulkConfig,
        final CachedConfig cached) {

        final boolean emitL2Evict = cached.emitsJpaAnnotations();
        final ParameterizedTypeName resultOfDomain
            = ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, context.domain);
        final ParameterizedTypeName resultOfId
            = ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, context.boxedId);

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addMethod(buildUpdateAllFilteredOverride(context, resultOfDomain, emitL2Evict));
            overridden.add(UPDATE_ALL_FILTERED);
            entityManagerRequired |= emitL2Evict;
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            builder.addMethod(buildPatchAllFilteredOverride(context, resultOfDomain, emitL2Evict));
            overridden.add(PATCH_ALL_FILTERED);
            entityManagerRequired |= emitL2Evict;
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addMethod(buildDeleteAllFilteredOverride(context, resultOfId, emitL2Evict));
            overridden.add(DELETE_ALL_FILTERED);
            entityManagerRequired |= emitL2Evict;
        }
    }

    private static MethodSpec buildBulkRequestOverride(
        final String name, final CacheWeaveContext context, final ParameterizedTypeName returnType,
        final ClassName iface, final TypeName payloadType) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addAnnotation(context.evictAllRegions())
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(
                ParameterSpec.builder(context.bulkRequestOf(payloadType), REQUEST_PARAM, Modifier.FINAL).build())
            .addParameter(context.limitsParam())
            .addStatement(RETURN_TEMPLATE, iface, name, REQUEST_PARAM + ", " + LIMITS_PARAM)
            .build();
    }

    private static
        MethodSpec buildDeleteAllByIdOverride(final CacheWeaveContext context, final ParameterizedTypeName resultOfId) {

        return MethodSpec.methodBuilder(DELETE_ALL_BY_ID)
            .addAnnotation(Override.class)
            .addAnnotation(context.evictAllRegions())
            .addModifiers(Modifier.PUBLIC)
            .returns(resultOfId)
            .addParameter(context.idsParam())
            .addParameter(context.limitsParam())
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_DELETE_ALL_BY_ID),
                DELETE_ALL_BY_ID, IDS_PARAM + ", " + LIMITS_PARAM)
            .build();
    }

    private static
        MethodSpec buildPatchAllOverride(final CacheWeaveContext context, final ParameterizedTypeName resultOfDomain) {

        return MethodSpec.methodBuilder(PATCH_ALL)
            .addAnnotation(Override.class)
            .addAnnotation(context.evictAllRegions())
            .addModifiers(Modifier.PUBLIC)
            .returns(resultOfDomain)
            .addParameter(
                ParameterSpec.builder(context.bulkRequestOf(SpringClassNames.PATCH), REQUEST_PARAM, Modifier.FINAL)
                    .build())
            .addParameter(
                ParameterSpec
                    .builder(ParameterizedTypeName.get(ClassName.get(List.class), context.boxedId), TARGET_IDS_PARAM,
                        Modifier.FINAL)
                    .build())
            .addParameter(context.limitsParam())
            .addStatement(RETURN_TEMPLATE,
                OwnedRowClassNames.serviceOf(context.metadata, SpringClassNames.SERVICE_PATCH_ALL), PATCH_ALL,
                REQUEST_PARAM + ", " + TARGET_IDS_PARAM + ", " + LIMITS_PARAM)
            .build();
    }

    private static MethodSpec buildUpdateAllFilteredOverride(
        final CacheWeaveContext context, final ParameterizedTypeName resultOfDomain, final boolean emitL2Evict) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(UPDATE_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addAnnotation(context.evictAllRegions())
            .addModifiers(Modifier.PUBLIC)
            .returns(resultOfDomain)
            .addParameter(ParameterSpec.builder(context.domain, TEMPLATE_PARAM, Modifier.FINAL).build())
            .addParameter(context.filterParam())
            .addParameter(context.limitsParam());
        final String superArgs = TEMPLATE_PARAM + ", " + FILTER_PARAM + ", " + LIMITS_PARAM;
        return appendFilteredBody(method, context, resultOfDomain, SpringClassNames.SERVICE_UPDATE_FILTERED,
            UPDATE_ALL_FILTERED, superArgs, emitL2Evict);
    }

    private static MethodSpec buildPatchAllFilteredOverride(
        final CacheWeaveContext context, final ParameterizedTypeName resultOfDomain, final boolean emitL2Evict) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(PATCH_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addAnnotation(context.evictAllRegions())
            .addModifiers(Modifier.PUBLIC)
            .returns(resultOfDomain)
            .addParameter(ParameterSpec.builder(SpringClassNames.PATCH, PATCH_PARAM, Modifier.FINAL).build())
            .addParameter(context.filterParam())
            .addParameter(context.limitsParam());
        final String superArgs = PATCH_PARAM + ", " + FILTER_PARAM + ", " + LIMITS_PARAM;
        return appendFilteredBody(method, context, resultOfDomain, SpringClassNames.SERVICE_PATCH_FILTERED,
            PATCH_ALL_FILTERED, superArgs, emitL2Evict);
    }

    private static MethodSpec buildDeleteAllFilteredOverride(
        final CacheWeaveContext context, final ParameterizedTypeName resultOfId, final boolean emitL2Evict) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(DELETE_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addAnnotation(context.evictAllRegions())
            .addModifiers(Modifier.PUBLIC)
            .returns(resultOfId)
            .addParameter(context.filterParam())
            .addParameter(context.limitsParam());
        final String superArgs = FILTER_PARAM + ", " + LIMITS_PARAM;
        return appendFilteredBody(method, context, resultOfId, SpringClassNames.SERVICE_DELETE_FILTERED,
            DELETE_ALL_FILTERED, superArgs, emitL2Evict);
    }

    private static MethodSpec appendFilteredBody(
        final MethodSpec.Builder method, final CacheWeaveContext context, final ParameterizedTypeName returnType,
        final ClassName iface, final String name, final String superArgs, final boolean emitL2Evict) {

        if (!emitL2Evict) {

            return method.addStatement(RETURN_TEMPLATE, iface, name, superArgs).build();
        }
        return method
            .addStatement("final $T " + RESULT_LOCAL + " = $T.super.$N($L)", returnType, iface, name, superArgs)
            .addStatement("$N.getEntityManagerFactory().getCache().evict($T.class)", ENTITY_MANAGER_FIELD,
                context.entityType)
            .addStatement("return " + RESULT_LOCAL)
            .build();
    }

    /**
     * Returns whether the weave's emitted overrides reference the
     * {@code entityManager} field for L2 eviction on {@code *Filtered}
     * ops. Used by {@code ServiceClassGenerator} to decide whether to
     * declare the field and accept it via constructor injection.
     *
     * @return {@code true} when at least one {@code *Filtered} override
     *         emits the L2-evict call.
     */
    public boolean needsEntityManager() {

        return entityManagerRequired;
    }

    /**
     * Predicate consulted by {@code ServiceClassGenerator} BEFORE the
     * constructor is finalised. Returns {@code true} when this weave's
     * eventual emission will need an {@code EntityManager} field
     * injected through the service constructor — i.e. the entity carries
     * {@code @Cached} with both the service and JPA tiers active AND at
     * least one {@code *Filtered} bulk op is exposed (whose
     * {@code CriteriaUpdate}/{@code CriteriaDelete} would bypass
     * Hibernate's automatic L2 invalidation without the explicit evict).
     *
     * @param  metadata   the entity metadata.
     * @param  bulkConfig the resolved bulk configuration.
     * @return            whether the service needs an {@code EntityManager}
     *                    constructor parameter.
     */
    public static boolean willNeedEntityManager(final EntityMetadata metadata, final BulkConfig bulkConfig) {

        final CachedConfig cached = metadata.dtoContext().cachedConfig();

        if (!weavesServiceCache(metadata) || !cached.emitsJpaAnnotations()) {

            return false;
        }
        final Set<BulkOperation> ops = bulkConfig.operations();
        return ops.contains(BulkOperation.UPDATE_FILTERED)
            || ops.contains(BulkOperation.PATCH_FILTERED)
            || ops.contains(BulkOperation.DELETE_FILTERED);
    }

    /**
     * One cache-annotated write override: whether the entity exposes the operation, the
     * method name the weave claims for it, and the factory building it.
     *
     * @param exposed whether the entity's operation set exposes this write.
     * @param method  the overridden method name.
     * @param factory builds the override from the resolved context.
     */
    private record WriteOverride(boolean exposed, String method, UnaryOverrideFactory factory) {}

    /**
     * Builds a write override from the resolved per-entity cache context.
     */
    @FunctionalInterface
    private interface UnaryOverrideFactory {

        /**
         * Builds the override.
         *
         * @param  context the resolved per-entity cache context.
         * @return         the emitted override.
         */
        MethodSpec apply(CacheWeaveContext context);
    }

    /**
     * Bundles the read-surface toggles consumed by the cache weave
     * into a single carrier so the public weave entry point stays
     * under the framework's boolean-parameter cap on public APIs.
     *
     * @param  filterEnabled whether the find-all surface is
     *                       filter-aware (drives which
     *                       {@code Service*} super-interface owns
     *                       the {@code findAll} default).
     * @param  countEnabled  whether the count surface is exposed
     *                       (no-arg {@code count()} is only cached
     *                       when this is {@code true}).
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    public record ReadSurfaceFlags(boolean filterEnabled, boolean countEnabled) {

        // Record canonical constructor — primitives need no validation.
    }
}
