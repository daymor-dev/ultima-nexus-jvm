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
 * Configures Hibernate runtime-tuning knobs for generated entities.
 *
 * <p>
 * Groups settings that affect how Hibernate handles the entity at
 * runtime: immutability, dynamic SQL generation, lifecycle
 * listeners, secondary table mapping, and soft-delete restore.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Persistence(immutable = true)
 * public record Country(@Nullable UUID id, String name, String code) {}
 * }
 *
 * <p>
 * This annotation may also be written on another annotation, so that a bundle
 * such as {@link CrudApi} carries it. That is why it is retained in the class
 * file and targets annotation types: a source-retained annotation is dropped
 * when the annotation carrying it is compiled, leaving a bundle shipped in a jar
 * with none of the configuration it declares.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntityConfig
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.ANNOTATION_TYPE
})
@Retention(RetentionPolicy.CLASS)
public @interface Persistence {

    /**
     * Whether the entity is immutable (read-only).
     *
     * <p>
     * When {@code true}, generates Hibernate's {@code @Immutable},
     * skips dirty checking, and filters write operations from the
     * generated CRUD surface.
     * </p>
     *
     * @return true for read-only entities
     */
    boolean immutable() default false;

    /**
     * Whether to use dynamic INSERT statements.
     *
     * <p>
     * When {@code true}, Hibernate generates SQL INSERT statements
     * that include only non-null columns. Useful for wide tables
     * with many nullable columns.
     * </p>
     *
     * @return true to enable dynamic inserts
     */
    boolean dynamicInsert() default false;

    /**
     * Whether to use dynamic UPDATE statements.
     *
     * <p>
     * When {@code true}, Hibernate generates SQL UPDATE statements
     * that include only modified columns.
     * </p>
     *
     * @return true to enable dynamic updates
     */
    boolean dynamicUpdate() default false;

    /**
     * Entity lifecycle listener classes.
     *
     * <p>
     * Generates {@code @EntityListeners({...})} on the entity.
     * Array order is execution order.
     * </p>
     *
     * @return the listener classes
     */
    Class<?>[] listeners() default {};

    /**
     * Secondary table mappings.
     *
     * <p>
     * Maps entity fields across multiple database tables.
     * Mainly useful for legacy database integration.
     * </p>
     *
     * @return the secondary table references
     */
    SecondaryTableRef[] secondaryTables() default {};

    /**
     * Whether to generate a restore endpoint for soft-deleted
     * entities.
     *
     * <p>
     * Only meaningful when {@link EntityConfig#softDelete()} is
     * {@code true}. Generates a native SQL
     * {@code UPDATE ... SET deleted = false} method and a
     * {@code POST /{id}/restore} endpoint.
     * </p>
     *
     * @return true to generate a restore endpoint
     */
    boolean restorable() default false;
}
