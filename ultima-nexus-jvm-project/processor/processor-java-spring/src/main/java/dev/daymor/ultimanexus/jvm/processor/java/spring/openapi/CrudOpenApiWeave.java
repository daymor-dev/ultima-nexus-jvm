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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.DefaultResponseCodeRegistry;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;

/**
 * Weaves the OpenAPI matrix of a stack's single-entity CRUD handlers: the same status matrix, operation summary,
 * security requirement and {@code consumes} override on every stack, with the handler signatures the stack names.
 *
 * <p>
 * Split from {@link ControllerOpenApiWeave}, which weaves the blocking controller's own fixed handler set, so a
 * stack with a different handler signature (the reactive one) reuses the decoration without re-declaring it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class CrudOpenApiWeave {

    /** The operations that address one row by its identifier, and so can answer {@code 404} and {@code 412}. */
    private static final Set<OperationKind> ADDRESSES_ONE_ROW
        = EnumSet.of(OperationKind.FIND_BY_ID, OperationKind.UPDATE, OperationKind.PATCH, OperationKind.DELETE_BY_ID);

    /** The operations whose request is validated: the writes of one entity and the grouped aggregate. */
    private static final Set<OperationKind> CARRIES_VALIDATED_BODY
        = EnumSet.of(OperationKind.SAVE, OperationKind.UPDATE, OperationKind.PATCH, OperationKind.AGGREGATE);

    private CrudOpenApiWeave() {

        // Not instantiable
    }

    /**
     * Decorates the single-entity CRUD handlers of a controller with the OpenAPI matrix of their operation: the
     * {@code @ApiResponses} status matrix, the {@code @Operation} of {@code @ApiMeta}, the security requirement,
     * the {@code Idempotency-Key} parameter of an idempotent entity and the {@code consumes} override of a write.
     * A handler the controller does not yet override is re-declared as a delegating override so the annotations
     * have a method to sit on.
     *
     * <p>
     * The stack names its own handlers, because the signature of a handler is the stack's: the blocking weave
     * builds its own, and the reactive one passes the {@code Mono}-returning peers.
     * </p>
     *
     * @param builder     the controller under construction.
     * @param metadata    the entity.
     * @param apiSecurity the application-wide security scheme.
     * @param apiInfo     the application-wide API information.
     * @param handlers    the handlers to decorate, in the order they are woven.
     */
    public static void addCrudOpenApi(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ApiSecurityConfig apiSecurity,
        final ApiInfoConfig apiInfo, final List<CrudHandler> handlers) {

        if (metadata.hasBaseType()) {

            return;
        }
        final ControllerOpenApiWeave.PreparedWeave weave
            = ControllerOpenApiWeave.prepare(metadata, apiSecurity, apiInfo);
        weaveCrud(builder, handlers, weave, weave.context());
    }

    /**
     * Decorates the single-entity CRUD handlers like {@link #addCrudOpenApi}, stamping the given runtime marker
     * instead of the servlet stack's, for a stack with its own {@code Idempotency-Key} filter.
     *
     * @param builder          the controller under construction.
     * @param metadata         the entity.
     * @param apiSecurity      the application-wide security scheme.
     * @param apiInfo          the application-wide API information.
     * @param handlers         the handlers to decorate, in the order they are woven.
     * @param idempotentMarker the stack's runtime {@code @Idempotent} marker.
     */
    public static void addCrudOpenApi(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ApiSecurityConfig apiSecurity,
        final ApiInfoConfig apiInfo, final List<CrudHandler> handlers, final AnnotationSpec idempotentMarker) {

        if (metadata.hasBaseType()) {

            return;
        }
        final ControllerOpenApiWeave.PreparedWeave weave
            = ControllerOpenApiWeave.prepare(metadata, apiSecurity, apiInfo, idempotentMarker);
        weaveCrud(builder, handlers, weave, weave.context());
    }

    private static void weaveCrud(
        final TypeSpec.Builder builder, final List<CrudHandler> handlers,
        final ControllerOpenApiWeave.PreparedWeave weave, final ControllerOpenApiWeave.WeaveContext context) {

        for (final CrudHandler handler: handlers) {

            ControllerOpenApiWeave.attachOrEmit(builder, handler.method(), handler.override(),
                DefaultResponseCodeRegistry.INSTANCE.codesFor(crudDescriptor(handler.kind(), weave.flags())), context,
                handler.kind());
        }
    }

    private static
        OperationDescriptor crudDescriptor(final OperationKind kind, final ControllerOpenApiWeave.EntityFlags flags) {

        final boolean byId = ADDRESSES_ONE_ROW.contains(kind);
        return new OperationDescriptor(kind, byId, CARRIES_VALIDATED_BODY.contains(kind), byId && flags.etag(),
            flags.securityEnabled(), flags.hasGating(), flags.immutable());
    }

    /**
     * A single-entity CRUD handler of a controller, as a stack names it.
     *
     * @param method   the handler's method name on the controller.
     * @param kind     the operation the handler serves.
     * @param override produces the delegating override when the controller does not declare the handler itself.
     */
    public record CrudHandler(String method, OperationKind kind, Supplier<MethodSpec> override) {

    }
}
