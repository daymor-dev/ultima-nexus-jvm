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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Declares what the service-tier cache weave injects into the generated service's constructor: the
 * {@code EntityManager} the filtered writes evict the second-level cache through, and the {@code CacheManager} the
 * guarded by-id read of a request-scoped entity serves payloads from.
 *
 * {@snippet :
 *
 * ServiceCacheDependencies.add(builder, constructor, metadata, bulkConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceCacheWeave
 * @see    GuardedReadWeave
 * @since  0.9.0
 */
@Internal
public final class ServiceCacheDependencies {

    private ServiceCacheDependencies() {

        // Not instantiable
    }

    /**
     * Adds the fields and constructor parameters the cache weave needs.
     *
     * @param builder     the service being built.
     * @param constructor the service's constructor.
     * @param metadata    the entity metadata.
     * @param bulkConfig  the resolved bulk configuration.
     */
    public static void add(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructor, final EntityMetadata metadata,
        final BulkConfig bulkConfig) {

        if (ServiceCacheWeave.willNeedEntityManager(metadata, bulkConfig)) {

            builder.addField(
                FieldSpec
                    .builder(SpringClassNames.ENTITY_MANAGER, ServiceCacheWeave.ENTITY_MANAGER_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
            constructor
                .addParameter(
                    ParameterSpec.builder(SpringClassNames.ENTITY_MANAGER, ServiceCacheWeave.ENTITY_MANAGER_FIELD)
                        .addModifiers(Modifier.FINAL)
                        .build())
                .addStatement("this.$N = $N", ServiceCacheWeave.ENTITY_MANAGER_FIELD,
                    ServiceCacheWeave.ENTITY_MANAGER_FIELD);
        }
        GuardedReadWeave.addCacheManager(builder, constructor, metadata, metadata.operations());
    }
}
