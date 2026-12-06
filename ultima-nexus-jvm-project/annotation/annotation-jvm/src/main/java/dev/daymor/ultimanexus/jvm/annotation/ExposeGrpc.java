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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Exposes an entity's use-case core over gRPC as a driving input
 * transport.
 *
 * <p>
 * {@code @ExposeGrpc} is the peer of {@link ExposeRest},
 * {@link ExposeMessaging}, {@link ExposeCli}, and {@link ExposeGraphQl}:
 * it adds another way to drive the <em>same</em> use cases rather than a
 * second implementation of them. The generator emits a {@code .proto}
 * file describing the entity's messages and service, plus a service
 * implementation whose procedures call the very input ports the REST
 * controller calls. No use-case logic is duplicated.
 * </p>
 *
 * <p>
 * Naming the transport replaces the conventional REST surface rather than
 * adding to it, so an entity carrying only {@code @ExposeGrpc} is
 * reachable over gRPC alone. List both annotations to serve both.
 * </p>
 *
 * {@snippet :
 * // A gRPC service on the gRPC port, no REST surface
 * @GenerateStack
 * @ExposeGrpc
 * @PersistJpa
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * <p>
 * The collection read is published as a <em>server-streaming</em>
 * procedure, so a client consumes rows as they are produced instead of
 * waiting for the whole page to be assembled. Because the {@code .proto}
 * is a real build artefact, any gRPC client in any language can be
 * generated from it.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    ExposeRest
 * @see    GrpcOperation
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ExposeGrpc {

    /**
     * The gRPC service name the entity is published under.
     *
     * <p>
     * When empty (the default), the entity's simple name suffixed with
     * {@code Service} is used, which matches the protobuf convention of
     * {@code PascalCase} service names. Set it to publish a stable
     * external name that survives renaming the Java type.
     * </p>
     *
     * @return the gRPC service name, or empty to derive it from the entity
     *         name
     */
    String value() default "";

    /**
     * The protobuf package the generated {@code .proto} declares.
     *
     * <p>
     * When empty (the default), the entity's Java package is used. The
     * protobuf package is what namespaces the service for clients
     * generated in other languages, so setting it explicitly is how a
     * published API keeps a wire-level name that does not follow the Java
     * package.
     * </p>
     *
     * @return the protobuf package, or empty to use the Java package
     */
    String protoPackage() default "";

    /**
     * Which lifecycle operations the gRPC surface carries.
     *
     * <p>
     * Empty (the default) carries every operation enabled on the core.
     * Naming a subset publishes only those procedures, letting an entity
     * offer full CRUD over REST while exposing, say, reads alone over
     * gRPC.
     * </p>
     *
     * @return the carried operations, or empty for all
     */
    GrpcOperation[] operations() default {};
}
