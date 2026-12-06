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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.TypeName;

/**
 * A single business-action method resolved from a {@code @GenerateStack}
 * source type, carrying everything the generators need to emit its
 * transport-neutral use case and per-transport adapters.
 *
 * <p>
 * The descriptor is transport-agnostic. It records the action's identity
 * and signature — name, classified {@link ActionShape}, parameters,
 * return type — and groups the endpoint-shaping customisation read from
 * {@code @Action} in an {@link ActionEndpoint}. Each transport generator
 * (REST now; messaging and HTTP client later) reads the same descriptor
 * to bind its boundary to the action's input port.
 * </p>
 *
 * @param  methodName   the source method name (for example {@code ship})
 * @param  shape        the action's classified shape
 * @param  parameters   the ordered method parameters (name and type),
 *                      excluding the implicit entity target
 * @param  returnType   the method's return type
 * @param  endpoint     the endpoint-shaping customisation from
 *                      {@code @Action} (path, HTTP method, summary, roles,
 *                      idempotency, async)
 * @param  presentation how the generated frontend renders the action, from
 *                      {@code @UiAction}
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record ActionDescriptor(
    String methodName, ActionShape shape, List<Parameter> parameters, TypeName returnType, ActionEndpoint endpoint,
    ActionPresentation presentation) {

    /**
     * Creates an action descriptor with a defensive copy of its
     * parameters.
     *
     * @param methodName   the source method name.
     * @param shape        the action shape.
     * @param parameters   the ordered parameters.
     * @param returnType   the return type.
     * @param endpoint     the endpoint customisation.
     * @param presentation how the frontend renders the action.
     */
    public ActionDescriptor {

        Objects.requireNonNull(presentation, "presentation");
        parameters = List.copyOf(parameters);
    }

    /**
     * Creates an action descriptor the frontend renders with its derived
     * defaults.
     *
     * @param  methodName the source method name.
     * @param  shape      the action shape.
     * @param  parameters the ordered parameters.
     * @param  returnType the return type.
     * @param  endpoint   the endpoint customisation.
     * @return            the descriptor.
     */
    public static ActionDescriptor of(
        final String methodName, final ActionShape shape, final List<Parameter> parameters, final TypeName returnType,
        final ActionEndpoint endpoint) {

        return new ActionDescriptor(methodName, shape, parameters, returnType, endpoint, ActionPresentation.DERIVED);
    }

    /**
     * Returns the resolved endpoint path segment.
     *
     * @return the path segment.
     */
    public String pathSegment() {

        return endpoint.pathSegment();
    }

    /**
     * Returns the resolved HTTP method.
     *
     * @return the HTTP method.
     */
    public String httpMethod() {

        return endpoint.httpMethod();
    }

    /**
     * Returns the explicit security roles permitted to invoke the
     * action, or an empty list when the action inherits the entity's
     * role matrix.
     *
     * @return the explicit role allow-list, possibly empty.
     */
    public List<String> roles() {

        return endpoint.roles();
    }

    /**
     * Returns whether the action is idempotent and should opt into the
     * framework's {@code Idempotency-Key} replay handling.
     *
     * @return {@code true} when the action is idempotent.
     */
    public boolean idempotent() {

        return endpoint.idempotent();
    }

    /**
     * Returns whether the action runs asynchronously.
     *
     * @return {@code true} when the action is asynchronous.
     */
    public boolean async() {

        return !endpoint.asyncMode().isEmpty();
    }

    /**
     * Returns whether an asynchronous action is fire-and-forget (no job
     * tracking). Meaningful only when {@link #async()} is {@code true}.
     *
     * @return {@code true} for a fire-and-forget async action.
     */
    public boolean isFireAndForget() {

        return "FIRE_AND_FORGET".equals(endpoint.asyncMode());
    }

    /**
     * Returns whether the action operates on a single entity target
     * loaded by id (every instance shape except the bulk mutation, which
     * operates on a filtered set, and the static shapes, which operate on
     * none).
     *
     * @return {@code true} when the action needs one entity loaded by id.
     */
    public boolean operatesOnTarget() {

        return !isStatic() && shape != ActionShape.BULK_MUTATION;
    }

    /**
     * Returns whether the action is a bulk mutation applied across the
     * filtered set.
     *
     * @return {@code true} for the bulk-mutation shape.
     */
    public boolean isBulk() {

        return shape == ActionShape.BULK_MUTATION;
    }

    /**
     * Returns the resolved bulk persistence strategy name
     * ({@code AUTO} / {@code ITERATIVE} / {@code SET_BASED}); meaningful
     * only for a bulk mutation.
     *
     * @return the bulk strategy name.
     */
    public String bulkStrategy() {

        return endpoint.bulkStrategy();
    }

    /**
     * Returns whether the action persists its result (self-mutation and
     * static factory).
     *
     * @return {@code true} when the returned value is saved.
     */
    public boolean persistsResult() {

        return shape == ActionShape.SELF_MUTATION
            || shape == ActionShape.STATIC_FACTORY
            || shape == ActionShape.BULK_MUTATION;
    }

    /**
     * Returns whether the action method is {@code static} — a factory or
     * a static computation invoked on the source type rather than on a
     * loaded instance.
     *
     * @return {@code true} for the static shapes.
     */
    public boolean isStatic() {

        return shape == ActionShape.STATIC_FACTORY || shape == ActionShape.STATIC_QUERY;
    }

    /**
     * Returns whether the action is a fire-and-forget command — a
     * mutation whose result a caller does not need back — and so makes
     * sense over a messaging command channel.
     *
     * <p>
     * The single-entity mutating shapes ({@link ActionShape#SELF_MUTATION},
     * {@link ActionShape#VOID}) and the collection-level
     * {@link ActionShape#STATIC_FACTORY} are commands: the inbound payload
     * carries the whole command and the action runs without a reply. The
     * read shapes ({@link ActionShape#QUERY},
     * {@link ActionShape#STATIC_QUERY}) are request-reply and are
     * excluded. The filter-driven {@link ActionShape#BULK_MUTATION} is
     * excluded here — it is a mass write keyed by a query-shaped filter,
     * grouped with the other bulk-by-body commands.
     * </p>
     *
     * @return {@code true} when the action is a messaging command.
     */
    public boolean isMessagingCommand() {

        return shape == ActionShape.SELF_MUTATION || shape == ActionShape.VOID || shape == ActionShape.STATIC_FACTORY;
    }

    /**
     * A single action parameter: its name and JavaPoet type.
     *
     * @param  name the parameter name.
     * @param  type the parameter type.
     * @author      Malcolm Rozé
     * @since       0.9.0
     */
    public record Parameter(String name, TypeName type) {}
}
