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
 * Marks a type for compile-time generation of a complete hexagonal
 * stack — entity, output ports, service, and input adapter — over which
 * transport and persistence adapters are layered as peers.
 *
 * <p>
 * This is the mid-level (Tier 2) code-generation annotation. The core
 * it generates is transport- and storage-neutral: the use cases are
 * reached through input ports and fulfil their work through output
 * ports, so any driving (input) adapter and any driven (output)
 * adapter can be attached as peers. A REST controller, a message
 * listener, a JPA repository, and a message producer are all such
 * adapters — none is privileged.
 * </p>
 *
 * <p>
 * For the conventional single-annotation case, REST and JPA are the
 * <em>applied defaults</em>: a {@code @GenerateStack} type that names no
 * adapter is exposed over REST ({@link ExposeRest}) and persisted
 * through JPA ({@link PersistJpa}), so the familiar full stack is
 * generated unchanged. Naming an input adapter switches off the REST
 * default; naming an output adapter switches off the JPA default;
 * naming one side does not suppress the other side's default. Opting
 * out of persistence entirely is done by naming a non-JPA output
 * adapter (for example a messaging output), which replaces the JPA
 * default — enabling a {@code messaging-in -> service -> messaging-out}
 * core with no database.
 * </p>
 *
 * {@snippet :
 * // Conventional stack — REST over JPA, by default
 * @GenerateStack
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Explicit peers: REST input, JPA output
 * @GenerateStack
 * @ExposeRest("/companies")
 * @PersistJpa
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Message-driven, persisted: messaging input, JPA output (default)
 * @GenerateStack
 * @ExposeMessaging(destination = "orders")
 * public record Order(@Nullable UUID id, String sku) {}
 * }
 *
 * <p>
 * This annotation may also be written on another annotation, which is how
 * {@link CrudApi} and {@link ReadOnlyApi} declare a whole stack in one place.
 * That is why it is retained in the class file and targets annotation types:
 * a source-retained annotation is dropped when the annotation carrying it is
 * compiled, so a bundle shipped in a jar would carry no trigger at all and the
 * types using it would generate nothing.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GenerateEntity
 * @see    CrudApi
 * @see    ExposeRest
 * @see    ExposeMessaging
 * @see    PersistJpa
 * @see    EntityConfig
 * @see    CrudOperation
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.ANNOTATION_TYPE
})
@Retention(RetentionPolicy.CLASS)
public @interface GenerateStack {

    /**
     * The REST resource path, applied when the core is exposed over
     * REST (the default, or via {@link ExposeRest}).
     *
     * <p>
     * When empty (the default), the path is auto-derived from
     * the class name by converting to kebab-case and pluralizing
     * (e.g., {@code Company} becomes {@code /companies}). Declaring
     * {@link ExposeRest#value()} sets the same path explicitly when
     * pairing REST with other adapters.
     * </p>
     *
     * @return the REST path, or empty for auto-derivation
     */
    String path() default "";

    /**
     * The CRUD operations to include in all generated classes.
     *
     * <p>
     * Defaults to all operations. This value is propagated to
     * every generated layer (repository, output port, service,
     * input adapter, controller).
     * </p>
     *
     * @return the operations to include
     */
    CrudOperation[] operations() default {
        CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID,
        CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID, CrudOperation.DELETE_BY_ID
    };

    /**
     * Entity configuration: table name, suffix, package, JPA
     * features (versioning, auditing, soft delete, inheritance).
     *
     * @return the entity configuration
     * @see    EntityConfig
     */
    EntityConfig entity() default @EntityConfig;
}
