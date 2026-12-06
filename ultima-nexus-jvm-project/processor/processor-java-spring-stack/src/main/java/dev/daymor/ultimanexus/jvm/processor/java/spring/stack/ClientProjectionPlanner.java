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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;

/**
 * Plans the typed-client methods for an entity's named projections, mirroring
 * the projection controller's dedicated path segments exactly.
 *
 * <p>
 * Each projection listed in {@code @Queryable(projections = {...})} contributes
 * two endpoints, and this planner emits one client method for each: a collection
 * method {@code findAll<Projection>} for {@code GET /<collectionSegment>} that
 * decodes a page of the projection record, and a by-id method
 * {@code find<Projection>ById} for {@code GET /{id}/<byIdSegment>} that decodes a
 * single projection record. The projection is a distinct wire type, so the
 * client returns the projection record rather than the entity response.
 * </p>
 *
 * {@snippet :
 *
 * List<ClientOperationDescriptor> ops = new ArrayList<>();
 * ClientProjectionPlanner.plan(ops, metadata, projectionConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationPlanner
 * @since  0.9.0
 */
final class ClientProjectionPlanner {

    /** The id path-parameter name. */
    private static final String ID = "id";

    /** HTTP GET. */
    private static final String GET = "GET";

    /** The path separator. */
    private static final String SLASH = "/";

    /** The by-id path prefix. */
    private static final String BY_ID_PREFIX = "/{id}/";

    /** The collection client-method prefix. */
    private static final String FIND_ALL_PREFIX = "findAll";

    /** The by-id client-method prefix. */
    private static final String FIND_PREFIX = "find";

    /** The by-id client-method suffix. */
    private static final String BY_ID_SUFFIX = "ById";

    private ClientProjectionPlanner() {

        // Not instantiable
    }

    /**
     * Appends the projection client operations to {@code operations}.
     *
     * @param operations       the accumulating operation list.
     * @param metadata         the entity metadata supplying the id type.
     * @param projectionConfig the resolved projection configuration.
     */
    static void plan(
        final List<ClientOperationDescriptor> operations, final EntityMetadata metadata,
        final ProjectionConfig projectionConfig) {

        if (!projectionConfig.enabled()) {

            return;
        }
        final TypeName idType = metadata.boxedIdType();

        for (final ProjectionDescriptor descriptor: projectionConfig.projections()) {

            operations.add(collectionOperation(descriptor));
            operations.add(byIdOperation(descriptor, idType));
        }
    }

    private static ClientOperationDescriptor collectionOperation(final ProjectionDescriptor descriptor) {

        return new ClientOperationDescriptor(FIND_ALL_PREFIX + descriptor.projectionSimpleName(), GET,
            SLASH + descriptor.collectionSegment(), List.of(), List.of(), null, ClientClassNames.CLIENT_PAGE,
            descriptor.projectionType(), ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }

    private static
        ClientOperationDescriptor byIdOperation(final ProjectionDescriptor descriptor, final TypeName idType) {

        return new ClientOperationDescriptor(FIND_PREFIX + descriptor.projectionSimpleName() + BY_ID_SUFFIX, GET,
            BY_ID_PREFIX + descriptor.byIdSegment(), List.of(new ClientParameter(ID, idType, ID)), List.of(), null,
            descriptor.projectionType(), null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }
}
