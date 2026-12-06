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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses, at compile time, an {@code @ExposeGrpc} entity the generated
 * gRPC service could not serve correctly.
 *
 * <p>
 * The service enforces the entity's {@code @Secured} role matrix per
 * procedure and drives the same use-case service the HTTP transport
 * drives. Some declarations reach further than that, and publishing the
 * procedures anyway would either open over gRPC what the same entity closes
 * over HTTP, or emit a service that does not compile:
 * </p>
 * <ul>
 * <li>{@code @PreAuth} expressions, which are evaluated against a
 * handler's arguments and have no procedure-level equivalent;</li>
 * <li>{@code @Secured(fieldAccess = true)}, whose per-field masking is
 * applied when a response is serialised to JSON, never to a protobuf
 * message;</li>
 * <li>{@code @OwnedBy} on the reactive stack, whose owner is read from a
 * reactive security context a gRPC call does not carry, so every caller
 * would be scoped as anonymous;</li>
 * <li>a user-supplied request or response DTO class that is not a record:
 * the service builds the request through the record's canonical
 * constructor and reads the response through its component accessors, as
 * it does for the generated records.</li>
 * </ul>
 *
 * <p>
 * Every generated DTO topology is supported: the service converts its
 * protobuf messages to and from the same request and response records the
 * REST controller binds.
 * </p>
 *
 * <p>
 * {@code @OwnedBy} holds over gRPC on the blocking stack. The use-case
 * service and persistence adapter a procedure drives decide each row's
 * owner and narrow every read and write to the caller, reading the caller
 * from the thread's security context — which the host framework's
 * authentication interceptor installs around every callback of the call,
 * so the procedure sees the same subject a REST request would.
 * </p>
 *
 * <p>
 * {@code @TenantScoped} holds over gRPC the same way: the host framework's
 * tenant interceptor binds the call's tenant around every callback of the
 * call, and the persistence layer confines each read and write to it as it
 * does for a REST request.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = GrpcExposurePrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcAccessRulesEmitter
 * @since  0.9.0
 */
public final class GrpcExposurePrecondition {

    /** Opens every diagnostic. */
    private static final String PREFIX = "@ExposeGrpc on entity ";

    private GrpcExposurePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that an {@code @ExposeGrpc} entity declares nothing the gRPC
     * service cannot honour.
     *
     * <p>
     * Inert for an entity that publishes no gRPC service. Otherwise each
     * unsupported declaration is reported as an error anchored on
     * {@code type}, so one compilation lists them all.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  type        the source declaration diagnostics are anchored on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the entity publishes no gRPC
     *                     service or everything it declares holds over
     *                     gRPC.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        if (!metadata.adapterPlan().hasGrpcInput()) {

            return true;
        }
        final boolean securityHonoured = securityHonoured(metadata, type, environment);
        return modelSupported(metadata, type, environment) && securityHonoured;
    }

    private static boolean securityHonoured(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();
        final String entity = metadata.entitySimpleName();
        boolean honoured = true;

        if (security.enabled() && security.preAuth().hasAnyExpression()) {

            honoured = reject(environment, preAuthMessage(entity), type);
        }

        if (security.enabled() && security.fieldAccess()) {

            honoured = reject(environment, fieldAccessMessage(entity), type);
        }

        if (metadata.owned() && metadata.adapterPlan().isReactive()) {

            honoured = reject(environment, ownershipMessage(entity), type);
        }

        return honoured;
    }

    private static boolean modelSupported(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        boolean supported = true;

        for (final String unsupported: GrpcWireShapes.unsupportedClasses(metadata, environment)) {

            supported = reject(environment, wireClassMessage(metadata.entitySimpleName(), unsupported), type);
        }
        return supported;
    }

    private static boolean reject(final SourceEnvironment environment, final String message, final SourceType type) {

        environment.error(message, type);
        return false;
    }

    private static String preAuthMessage(final String entity) {

        return PREFIX
            + entity
            + " cannot enforce its @PreAuth expressions: they are evaluated against an HTTP handler's arguments, "
            + "and a gRPC procedure is authorised before its request is read. Express the rule through "
            + "@Secured(readRoles/writeRoles/deleteRoles), which gRPC enforces per procedure, or remove @ExposeGrpc.";
    }

    private static String fieldAccessMessage(final String entity) {

        return PREFIX
            + entity
            + " cannot apply @Secured(fieldAccess = true): restricted fields are masked when a response is "
            + "serialised to JSON, and a protobuf message would carry them unmasked. Keep restricted fields on an "
            + "entity that is not exposed over gRPC, or remove @ExposeGrpc.";
    }

    private static String ownershipMessage(final String entity) {

        return PREFIX
            + entity
            + " cannot narrow rows to their @OwnedBy owner on the reactive stack: the owner is read from the "
            + "reactive security context, which a gRPC call does not carry, so every caller would be scoped as "
            + "anonymous. Expose the owned entity over reactive REST, which narrows every read and write to the "
            + "caller, or over gRPC from the blocking stack.";
    }

    private static String wireClassMessage(final String entity, final String wireClass) {

        return PREFIX
            + entity
            + " cannot bind the DTO class "
            + wireClass
            + ": the gRPC service builds a request through a record's canonical constructor and reads a response "
            + "through its component accessors, and this class is not a record the compilation can see. Declare "
            + wireClass
            + " as a record, or let @GenerateDto generate it.";
    }
}
