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
 * Exposes an entity's use-case core over GraphQL as a driving input
 * transport.
 *
 * <p>
 * {@code @ExposeGraphQl} is the peer of {@link ExposeRest},
 * {@link ExposeMessaging}, and {@link ExposeCli}: it adds a second way to
 * drive the <em>same</em> use cases rather than a second implementation
 * of them. The generator emits a {@code .graphqls} schema fragment
 * describing the entity's type, queries, and mutations, plus an annotated
 * controller whose resolvers call the very input ports the REST
 * controller calls. No use-case logic is duplicated.
 * </p>
 *
 * <p>
 * Naming the transport replaces the conventional REST surface rather than
 * adding to it, so an entity carrying only {@code @ExposeGraphQl} is
 * reachable over GraphQL alone. List both annotations to serve both.
 * </p>
 *
 * {@snippet :
 * // Queries and mutations at POST /graphql, no REST surface
 * @GenerateStack
 * @ExposeGraphQl
 * @PersistJpa
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * <p>
 * Relationship fields are resolved in batch, so a query selecting a
 * related entity across a list of parents issues one additional lookup
 * rather than one per parent. Adding {@link Events} additionally exposes
 * a subscription that pushes the entity's committed changes to
 * subscribed clients.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    ExposeRest
 * @see    GraphQlOperation
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ExposeGraphQl {

    /**
     * The GraphQL type name the entity is published under.
     *
     * <p>
     * When empty (the default), the entity's simple name is used, which
     * already matches the GraphQL convention of {@code PascalCase} type
     * names. Set it to publish a stable external name that survives
     * renaming the Java type.
     * </p>
     *
     * @return the GraphQL type name, or empty to use the entity name
     */
    String value() default "";

    /**
     * Which lifecycle operations the GraphQL surface carries.
     *
     * <p>
     * Empty (the default) carries every operation enabled on the core.
     * Naming a subset publishes only those fields, letting an entity
     * offer full CRUD over REST while exposing, say, reads alone over
     * GraphQL.
     * </p>
     *
     * @return the carried operations, or empty for all
     */
    GraphQlOperation[] operations() default {};

    /**
     * Whether a subscription field publishing the entity's committed
     * changes is generated.
     *
     * <p>
     * Enabled by default, and honoured only when the entity also
     * publishes domain events via {@link Events} — a subscription with no
     * event stream behind it would never emit. The subscription carries
     * the same change payload as the streaming transport and respects the
     * same tenant and authorization scoping as the queries.
     * </p>
     *
     * @return {@code true} to generate a subscription field
     */
    boolean subscription() default true;
}
