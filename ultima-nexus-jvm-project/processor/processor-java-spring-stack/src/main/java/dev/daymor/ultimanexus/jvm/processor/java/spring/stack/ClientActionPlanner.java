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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponents;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;

/**
 * Plans one typed-client method per business {@code @Action} the entity
 * declares, mirroring the server-side action controller mapping exactly.
 *
 * <p>
 * For each action the planner reproduces the endpoint the action controller
 * emits: an instance action targets {@code /{id}/<segment>}, a static or bulk
 * action targets the collection-level {@code /<segment>}, the HTTP method is the
 * one the action resolved to, the request body is the generated
 * {@code {Entity}{Verb}Command} record when the action takes parameters, and the
 * decoded response is the action's declared return type (a {@code void} action
 * decodes nothing). A bulk action flattens the entity's typed filter into the
 * same form-style query parameters the list endpoint uses, so the client selects
 * the target set exactly as the server's {@code @ModelAttribute} binding expects.
 * </p>
 *
 * {@snippet :
 *
 * List<ClientOperationDescriptor> ops = new ArrayList<>();
 * ClientActionPlanner.plan(ops, metadata, queryConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationPlanner
 * @since  0.9.0
 */
final class ClientActionPlanner {

    /** The id path-parameter name. */
    private static final String ID = "id";

    /** The path prefix for an instance action. */
    private static final String INSTANCE_PREFIX = "/{id}/";

    /** The path prefix for a collection-level action. */
    private static final String COLLECTION_PREFIX = "/";

    /** The bulk-action filter method-parameter name. */
    private static final String FILTER = "filter";

    private ClientActionPlanner() {

        // Not instantiable
    }

    /**
     * Appends one client operation per declared action to {@code operations}.
     *
     * @param operations  the accumulating operation list.
     * @param metadata    the entity metadata.
     * @param queryConfig the resolved query configuration for the entity's typed
     *                    filter (used to flatten a bulk action's filter).
     */
    static void plan(
        final List<ClientOperationDescriptor> operations, final EntityMetadata metadata,
        final QueryConfig queryConfig) {

        if (!metadata.hasActions()) {

            return;
        }
        final ActionNaming naming = new ActionNaming(metadata);

        for (final ActionDescriptor action: metadata.actions().actions()) {

            operations.add(actionOperation(metadata, naming, action, queryConfig));
        }
    }

    private static ClientOperationDescriptor actionOperation(
        final EntityMetadata metadata, final ActionNaming naming, final ActionDescriptor action,
        final QueryConfig queryConfig) {

        final List<ClientParameter> pathParameters = new ArrayList<>();
        final List<ClientParameter> queryParameters = new ArrayList<>();

        if (action.operatesOnTarget()) {

            pathParameters.add(new ClientParameter(ID, metadata.boxedIdType(), ID));
        }

        if (action.isBulk()) {

            appendFilterParameters(queryParameters, metadata, queryConfig);
        }

        return new ClientOperationDescriptor(action.methodName(), action.httpMethod(), pathOf(action), pathParameters,
            queryParameters, requestBodyTypeOf(naming, action), responseTypeOf(metadata, action), null,
            ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }

    private static @Nullable TypeName requestBodyTypeOf(final ActionNaming naming, final ActionDescriptor action) {

        if (action.parameters().isEmpty()) {

            return null;
        }
        return naming.commandType(action);
    }

    private static void appendFilterParameters(
        final List<ClientParameter> queryParameters, final EntityMetadata metadata, final QueryConfig queryConfig) {

        final ClassName filterType = DomainTypes.filterRequestOf(metadata);

        for (final QueryRequestComponent component: QueryRequestComponents.of(queryConfig)) {

            queryParameters.add(new ClientParameter(component.name(), filterType, component.name(), FILTER));
        }
    }

    private static String pathOf(final ActionDescriptor action) {

        if (action.operatesOnTarget()) {

            return INSTANCE_PREFIX + action.pathSegment();
        }
        return COLLECTION_PREFIX + action.pathSegment();
    }

    private static @Nullable TypeName responseTypeOf(final EntityMetadata metadata, final ActionDescriptor action) {

        return switch (action.shape()) {

            case VOID -> null;
            case SELF_MUTATION, STATIC_FACTORY -> DomainTypes.responseOf(metadata);
            case QUERY, STATIC_QUERY, BULK_MUTATION -> nonVoidReturn(action);
        };
    }

    private static @Nullable TypeName nonVoidReturn(final ActionDescriptor action) {

        final TypeName returnType = action.returnType();

        if (TypeName.VOID.equals(returnType)) {

            return null;
        }
        return returnType.box();
    }
}
