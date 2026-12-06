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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponents;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Assembles the backend-neutral endpoint model a generated typed client
 * renders.
 *
 * <p>
 * The single place the framework's scattered server-side endpoint shape is
 * collapsed into one flat, ordered list of
 * {@link ClientOperationDescriptor}s. It reads the entity's operation set and
 * generated request / response DTO types — the same model that drives the
 * controller generator — and produces one descriptor per client method, so the
 * {@link TypedClientGenerator} (and, later, an emitter for another target
 * language) never re-walks the controller decision tree. Beyond base CRUD it
 * delegates to the per-family planners — {@link ClientActionPlanner},
 * {@link ClientStateMachinePlanner}, {@link ClientRelationshipPlanner}, and
 * {@link ClientProjectionPlanner}, and {@link ClientFilePlanner} — so a client
 * method is emitted for every business action, lifecycle transition,
 * relationship sub-resource, named projection, and file attachment the entity's
 * REST API exposes.
 * </p>
 *
 * {@snippet :
 *
 * List<ClientOperationDescriptor> operations
 *     = ClientOperationPlanner.plan(metadata, queryConfig, projectionConfig, storeFileConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationDescriptor
 * @see    TypedClientGenerator
 * @since  0.9.0
 */
final class ClientOperationPlanner {

    /** The id path-parameter name. */
    private static final String ID = "id";

    /** The id placeholder path segment. */
    private static final String BY_ID = "/{id}";

    /** The restore sub-resource path segment. */
    private static final String BY_ID_RESTORE = "/{id}/restore";

    /** The business-key lookup path segment. */
    private static final String BY_BUSINESS_KEY = "/by-business-key";

    /** The path variable of a one-property business key. */
    private static final String BUSINESS_KEY_VALUE = "value";

    /** The resource-root path. */
    private static final String ROOT = "/";

    /** HTTP GET. */
    private static final String GET = "GET";

    /** HTTP POST. */
    private static final String POST = "POST";

    /** HTTP PUT. */
    private static final String PUT = "PUT";

    /** HTTP PATCH. */
    private static final String PATCH = "PATCH";

    /** HTTP DELETE. */
    private static final String DELETE = "DELETE";

    /** HTTP HEAD. */
    private static final String HEAD = "HEAD";

    /** The count sub-resource path segment. */
    private static final String COUNT_PATH = "/count";

    /** The soft-deleted sub-resource path segment. */
    private static final String DELETED_PATH = "/deleted";

    /** The paged-list operation name. */
    private static final String FIND_ALL = "findAll";

    /** The count operation name. */
    private static final String COUNT = "count";

    /** The soft-deleted-list operation name. */
    private static final String FIND_ALL_DELETED = "findAllDeleted";

    /** The collection operations a Java client renders in a richer spelling of its own. */
    private static final Set<String> COLLECTION_OPERATIONS = Set.of(FIND_ALL, COUNT, FIND_ALL_DELETED);

    /** The page-number query parameter. */
    private static final String PAGE = "page";

    /** The page-size query parameter. */
    private static final String SIZE = "size";

    /** The sort query parameter. */
    private static final String SORT = "sort";

    private ClientOperationPlanner() {

        // Not instantiable
    }

    /**
     * Plans the ordered endpoint model for the entity's typed client — base
     * CRUD followed by the business-action, lifecycle-transition, relationship,
     * and named-projection families.
     *
     * @param  metadata         the entity metadata.
     * @param  queryConfig      the resolved query configuration (for a bulk
     *                          action's typed filter).
     * @param  projectionConfig the resolved projection configuration.
     * @param  capabilities     what the client offers beyond the entity's
     *                          own CRUD surface.
     * @return                  the ordered client operations, never
     *                          {@code null}.
     */
    static List<ClientOperationDescriptor> plan(
        final EntityMetadata metadata, final QueryConfig queryConfig, final ProjectionConfig projectionConfig,
        final ClientCapabilities capabilities) {

        // Narrowed here rather than at each caller, so the typed client and the multiplatform client
        // cannot disagree about which filters exist: a parameter the server never binds is a filter
        // the client believes it applied, and an unfiltered 200 looks exactly like a filtered one.
        final QueryConfig servable = BackendFilterShapes.servableOn(queryConfig, metadata);
        final List<ClientOperationDescriptor> operations = new ArrayList<>();
        addReadOperations(operations, metadata);
        addListOperations(operations, metadata, servable);
        addWriteOperations(operations, metadata);
        ClientActionPlanner.plan(operations, metadata, servable);
        ClientStateMachinePlanner.plan(operations, metadata);
        ClientRelationshipPlanner.plan(operations, metadata);
        ClientSubResourcePlanner.plan(operations, metadata);
        ClientProjectionPlanner.plan(operations, metadata, projectionConfig);
        ClientPreviewPlanner.plan(operations, metadata);
        ClientFilePlanner.plan(operations, metadata, capabilities.storeFiles());
        ClientExportPlanner.plan(operations, capabilities.export());
        ClientHistoryPlanner.plan(operations, metadata, capabilities.history());
        ClientPrivacyPlanner.plan(operations, capabilities.privacy());
        ClientWebhookPlanner.plan(operations, capabilities.webhook());
        return operations;
    }

    /**
     * Returns whether the named operation returns a collection.
     *
     * <p>
     * These are planned like every other operation, so a target holding only
     * the descriptor still emits them. A Java client can do better: it hands
     * the caller the generated {@code FilterRequest} record and a typed
     * {@code ClientPage} rather than the flat query parameters a descriptor can
     * describe. The Java emitter therefore skips these names and lets
     * {@link ClientListMethods} render them, which keeps one planned operation
     * set behind two spellings instead of two operation sets.
     * </p>
     *
     * @param  methodName the planned operation's method name.
     * @return            {@code true} when the operation returns a collection.
     */
    static boolean isCollectionOperation(final String methodName) {

        return COLLECTION_OPERATIONS.contains(methodName);
    }

    private static
        void addReadOperations(final List<ClientOperationDescriptor> operations, final EntityMetadata metadata) {

        final CrudOperationSet ops = metadata.operations();
        final TypeName idType = metadata.boxedIdType();
        final ClassName response = DomainTypes.responseOf(metadata);

        if (ops.hasFindById()) {

            operations.add(readByIdOperation("findById", GET, idType, response));
        }

        if (ops.hasExistsById()) {

            operations.add(readByIdOperation("existsById", HEAD, idType, TypeName.BOOLEAN));
        }

        if (metadata.hasBusinessKey()) {

            operations.add(findByBusinessKeyOperation(metadata.businessKey(), response));
        }
    }

    // The route the server exposes: one {value} segment for a one-property key, one segment per property otherwise.
    private static
        ClientOperationDescriptor findByBusinessKeyOperation(final BusinessKeyField key, final ClassName response) {

        final List<ClientParameter> parameters = new ArrayList<>();
        final StringBuilder path = new StringBuilder(BY_BUSINESS_KEY);

        for (final BusinessKeyField.Component component: key.components()) {

            final String wireName;

            if (key.isCompound()) {

                wireName = component.fieldName();
            } else {

                wireName = BUSINESS_KEY_VALUE;
            }
            path.append("/{").append(wireName).append('}');
            parameters.add(new ClientParameter(component.fieldName(), component.type().box(), wireName));
        }
        return new ClientOperationDescriptor("findByBusinessKey", GET, path.toString(), parameters, List.of(), null,
            response, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }

    /**
     * Names the collection-returning operations, which a target renders from
     * the descriptor's {@code elementType} rather than from a response type.
     *
     * <p>
     * The typed filter travels as one flat query parameter per component of
     * {@link QueryRequestComponents} — the same decomposition the server binds
     * — because a descriptor has to describe the wire, and only a Java client
     * can hand a caller the generated {@code FilterRequest} record that
     * assembles them.
     * </p>
     *
     * @param operations  the operation list being assembled.
     * @param metadata    the entity metadata.
     * @param queryConfig the resolved query configuration.
     */
    private static void addListOperations(
        final List<ClientOperationDescriptor> operations, final EntityMetadata metadata,
        final QueryConfig queryConfig) {

        final CrudOperationSet ops = metadata.operations();
        final ClassName response = DomainTypes.responseOf(metadata);

        if (ops.hasFindAll()) {

            final List<ClientParameter> query = new ArrayList<>(filterParameters(queryConfig));
            query.add(new ClientParameter(PAGE, ClassName.get(Integer.class), PAGE));
            query.add(new ClientParameter(SIZE, ClassName.get(Integer.class), SIZE));
            query.add(new ClientParameter(SORT, ClassName.get(String.class), SORT));
            operations.add(new ClientOperationDescriptor(FIND_ALL, GET, ROOT, List.of(), query, null, null, response,
                ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        }

        if (ops.hasCount()) {

            operations
                .add(new ClientOperationDescriptor(COUNT, GET, COUNT_PATH, List.of(), filterParameters(queryConfig),
                    null, TypeName.LONG.box(), null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            operations.add(new ClientOperationDescriptor(FIND_ALL_DELETED, GET, DELETED_PATH, List.of(), List.of(),
                null, null, response, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        }
    }

    /**
     * Decomposes a query configuration into the flat filter query parameters the server binds.
     *
     * @param  queryConfig the servable query configuration.
     * @return             one parameter per filter component, in the server's order.
     */
    static List<ClientParameter> filterParameters(final QueryConfig queryConfig) {

        final List<ClientParameter> parameters = new ArrayList<>();

        for (final QueryRequestComponent component: QueryRequestComponents.of(queryConfig)) {

            // The component's own type, not String: a `*In` family member is a List, a numeric
            // comparison is an Int, and an `*IsNull` flag is a Boolean. Typing them all as String
            // made the list family unusable without hand-joining commas, and let "no" bind to false.
            parameters.add(new ClientParameter(component.name(), component.type(), component.name()));
        }
        return parameters;
    }

    private static
        void addWriteOperations(final List<ClientOperationDescriptor> operations, final EntityMetadata metadata) {

        final CrudOperationSet ops = metadata.operations();
        final TypeName idType = metadata.boxedIdType();
        final ClassName request = DomainTypes.requestOf(metadata);
        final ClassName response = DomainTypes.responseOf(metadata);

        if (ops.exposesSave()) {

            operations.add(new ClientOperationDescriptor("save", POST, ROOT, List.of(), List.of(), request, response,
                null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        }

        if (ops.hasUpdateById()) {

            operations.add(writeByIdOperation("updateById", PUT, idType, request, response));
        }

        if (ops.hasPatchById()) {

            operations
                .add(writeByIdOperation("patchById", PATCH, idType, DomainTypes.patchRequestOf(metadata), response));
        }

        if (ops.hasDeleteById()) {

            operations.add(readByIdOperation("deleteById", DELETE, idType, null));
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            operations.add(new ClientOperationDescriptor("restoreById", POST, BY_ID_RESTORE,
                List.of(new ClientParameter(ID, idType, ID)), List.of(), null, null, null, ClientOperationKind.EXCHANGE,
                ClientPathBase.ENTITY));
        }
    }

    private static ClientOperationDescriptor readByIdOperation(
        final String name, final String method, final TypeName idType, final TypeName responseType) {

        return new ClientOperationDescriptor(name, method, BY_ID, List.of(new ClientParameter(ID, idType, ID)),
            List.of(), null, responseType, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }

    private static ClientOperationDescriptor writeByIdOperation(
        final String name, final String method, final TypeName idType, final TypeName requestType,
        final TypeName responseType) {

        return new ClientOperationDescriptor(name, method, BY_ID, List.of(new ClientParameter(ID, idType, ID)),
            List.of(), requestType, responseType, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }
}
