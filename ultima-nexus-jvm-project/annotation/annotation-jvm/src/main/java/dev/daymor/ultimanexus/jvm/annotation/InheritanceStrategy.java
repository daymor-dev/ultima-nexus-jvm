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

/**
 * Specifies the JPA inheritance mapping strategy for generated
 * entity classes.
 *
 * <p>
 * This enum is used as the element type for the
 * {@code inheritance} attribute on {@link GenerateEntity} and
 * related annotations. It maps directly to the standard JPA
 * {@code InheritanceType} values, with an additional
 * {@link #NONE} value indicating no inheritance and a
 * {@link #MAPPED_SUPERCLASS} value for shared field extraction
 * without a table.
 * </p>
 *
 * {@snippet :
 * // Parent entity with single-table inheritance
 * @GenerateEntity(inheritance = InheritanceStrategy.SINGLE_TABLE)
 * public record Vehicle(@Nullable UUID id, String make) {}
 *
 * // Child entity
 * @GenerateEntity(discriminatorValue = "CAR")
 * public record Car(@Nullable UUID id, String make, int doors) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    InheritanceConfig#strategy()
 * @since  0.9.0
 */
public enum InheritanceStrategy {

    /**
     * No inheritance strategy (default). The generated entity
     * is a standalone entity with its own table.
     */
    NONE,

    /**
     * Single-table inheritance. All classes in the hierarchy
     * share one table, with a discriminator column to
     * distinguish types. Best query performance, but columns
     * from all subtypes are present in the table.
     */
    SINGLE_TABLE,

    /**
     * Joined-table inheritance. Each class in the hierarchy has
     * its own table, joined by primary/foreign key. Normalized
     * schema, but requires joins for polymorphic queries.
     */
    JOINED,

    /**
     * Table-per-class inheritance. Each concrete class has its
     * own table containing all columns. No joins for single-type
     * queries, but polymorphic queries require UNION.
     */
    TABLE_PER_CLASS,

    /**
     * Mapped superclass. The annotated type is not an entity
     * itself — it provides shared fields (like {@code id},
     * {@code version}, audit timestamps) to its subclasses
     * without a table. Subclasses cannot be queried
     * polymorphically.
     */
    MAPPED_SUPERCLASS
}
