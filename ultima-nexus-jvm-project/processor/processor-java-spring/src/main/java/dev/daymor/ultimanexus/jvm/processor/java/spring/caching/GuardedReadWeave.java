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

import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Weaves the service-tier cache of an entity whose rows are narrowed to the caller or to the tenant.
 *
 * <p>
 * Such an entity's rows differ by caller: whether a caller may read a row depends on its owner, on read grants, on
 * publication and on the tenant, all of which change outside the cached row, so no key can make an entry safe to share
 * and also current. The by-id read therefore asks the persistence layer, on every call, whether the caller may read
 * the row (the existence check applies the owner scope and the tenant confinement and never reads the cache), and only
 * then serves the payload from the cache, loading it on a miss through the entity's own read. The payload is the same
 * for every caller who may read the row, so one entry per row serves them all, and a revoked grant, a transferred row
 * or an erased owner takes effect on the next read. The list, the count and the existence check of such an entity are
 * never cached: what they answer differs by caller.
 * </p>
 *
 * {@snippet :
 *
 * GuardedReadWeave.addFindByIdOverride(builder, ops, context, cached.operations(), overridden);
 * // public Account findById(final UUID id) {
 * // if (!getOutputPortExistsById().existsById(id)) { throw new NotFoundException(getModelClass(), id); }
 * // return GuardedPayloadCache.load(cacheManager, "account", id, () -> ServiceFindById.super.findById(id));
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceCacheWeave
 * @since  0.9.0
 */
@Internal
public final class GuardedReadWeave {

    /** Field name of the injected {@code CacheManager}. */
    private static final String CACHE_MANAGER_FIELD = "cacheManager";

    /** The identifier parameter. */
    private static final String ID_PARAM = "id";

    /** The by-id read's name. */
    private static final String FIND_BY_ID = "findById";

    private GuardedReadWeave() {

        // Not instantiable
    }

    /**
     * Declares the {@code cacheManager} field and constructor parameter the guarded read needs, when it applies.
     *
     * @param builder     the service being built.
     * @param constructor the service's constructor.
     * @param metadata    the entity metadata.
     * @param ops         the resolved CRUD operation set.
     */
    static void addCacheManager(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructor, final EntityMetadata metadata,
        final CrudOperationSet ops) {

        if (!applies(metadata, ops)) {

            return;
        }
        builder.addField(FieldSpec
            .builder(SpringCacheClassNames.CACHE_MANAGER, CACHE_MANAGER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build());
        constructor.addParameter(ParameterSpec.builder(SpringCacheClassNames.CACHE_MANAGER, CACHE_MANAGER_FIELD)
            .addModifiers(Modifier.FINAL)
            .build()).addStatement("this.$N = $N", CACHE_MANAGER_FIELD, CACHE_MANAGER_FIELD);
    }

    /**
     * Adds the guarded by-id read, when it applies.
     *
     * @param builder    the service being built.
     * @param ops        the resolved CRUD operation set.
     * @param context    the per-entity cache context.
     * @param operations which operations the application caches.
     * @param overridden collects the names of the methods the weave overrides.
     */
    static void addFindByIdOverride(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final CacheWeaveContext context,
        final CacheOperationsConfig operations, final Set<String> overridden) {

        if (!guardsPayloadRead(ops, operations)) {

            return;
        }
        builder.addMethod(MethodSpec.methodBuilder(FIND_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(context.domain)
            .addParameter(context.idParam())
            .beginControlFlow("if (!getOutputPortExistsById().existsById($N))", ID_PARAM)
            .addStatement("throw new $T(getModelClass(), $N)", OwnedRowClassNames.NOT_FOUND_EXCEPTION, ID_PARAM)
            .endControlFlow()
            .addStatement("return $T.load($N, $S, $N, () -> $T.super.$N($N))",
                SpringCacheClassNames.GUARDED_PAYLOAD_CACHE, CACHE_MANAGER_FIELD, context.byIdRegion, ID_PARAM,
                SpringClassNames.SERVICE_FIND_BY_ID, FIND_BY_ID, ID_PARAM)
            .build());
        overridden.add(FIND_BY_ID);
    }

    private static boolean applies(final EntityMetadata metadata, final CrudOperationSet ops) {

        final CachedConfig cached = metadata.dtoContext().cachedConfig();
        return cached.emitsServiceAnnotations()
            && metadata.requestScopedRows()
            && guardsPayloadRead(ops, cached.operations());
    }

    // The service reaches the output port that decides access through the existence check, which the existence,
    // update, patch and delete surfaces all bring.
    private static boolean guardsPayloadRead(final CrudOperationSet ops, final CacheOperationsConfig operations) {

        return ops.hasFindById()
            && operations.findById()
            && (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById());
    }
}
