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
 * Marks a type for compile-time generation of an entire Spring
 * Boot application from inner type definitions.
 *
 * <p>
 * This is the top-level (Tier 3) code-generation annotation.
 * When placed on a class, the annotation processor scans its
 * enclosed inner records, interfaces, and classes, and generates
 * a complete CRUD stack for each one (entity, repository, output
 * port, service, input adapter, controller). It also generates
 * a {@code @SpringBootApplication} main class.
 * </p>
 *
 * {@snippet :
 * @GenerateApplication(@EntityConfig(versioned = true, auditable = true))
 * public final class MyApp {
 *
 *     public record Company(@Nullable UUID id, String name) {}
 *
 *     public record Department(@Nullable UUID id, String title) {}
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    EntityConfig
 * @see    CrudOperation
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateApplication {

    /**
     * Default entity configuration for all inner types.
     *
     * <p>
     * Shorthand: {@code @GenerateApplication(@EntityConfig(...))}
     * sets this value directly. Inner types with an explicit
     * {@link GenerateStack} annotation may override these values
     * via their own {@link GenerateStack#entity()}.
     * </p>
     *
     * @return the default entity configuration
     * @see    EntityConfig
     */
    EntityConfig value() default @EntityConfig;

    /**
     * The default CRUD operations for inner types that do not
     * carry their own {@link GenerateStack} annotation.
     *
     * <p>
     * Defaults to all operations. Inner types with an explicit
     * {@link GenerateStack} annotation override this value.
     * </p>
     *
     * @return the default operations
     */
    CrudOperation[] defaultOperations() default {
        CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.EXISTS_BY_ID, CrudOperation.UPDATE_BY_ID,
        CrudOperation.PATCH_BY_ID, CrudOperation.DELETE_BY_ID
    };

    /**
     * The name for the generated {@code @SpringBootApplication}
     * class.
     *
     * <p>
     * When empty (the default), the name is derived from the
     * annotated class name with an {@code Application} suffix.
     * </p>
     *
     * @return the application class name, or empty
     */
    String applicationName() default "";

    /**
     * Default REST path prefix for all inner entities.
     *
     * <p>
     * When empty (the default), each entity's path is
     * auto-derived from its class name.
     * </p>
     *
     * @return the default path prefix, or empty for none
     */
    String defaultPath() default "";

    /**
     * Default table name prefix for all inner entities.
     *
     * <p>
     * When empty (the default), each entity's table name
     * is auto-derived from its class name.
     * </p>
     *
     * @return the default table prefix, or empty for none
     */
    String defaultTablePrefix() default "";
}
