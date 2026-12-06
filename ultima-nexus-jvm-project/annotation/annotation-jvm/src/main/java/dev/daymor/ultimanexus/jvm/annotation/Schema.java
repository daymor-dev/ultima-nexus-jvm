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
 * Configures database schema hints for generated entities:
 * indexes, unique constraints, and full-text search columns.
 *
 * {@snippet :
 * @GenerateStack
 * @Schema(indexes = @Index(name = "idx_name", columns = {
 *     "name"
 * }), uniqueConstraints = @UniqueConstraint(columns = {
 *     "email"
 * }))
 * public record Company(@Nullable UUID id, String name, String email) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Index
 * @see    UniqueConstraint
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Schema {

    /**
     * Database indexes to generate on the entity table.
     *
     * @return the index definitions
     */
    Index[] indexes() default {};

    /**
     * Unique constraints on the entity table.
     *
     * @return the unique constraint definitions
     */
    UniqueConstraint[] uniqueConstraints() default {};

    /**
     * Table-level {@code CHECK} constraints to emit as SQL
     * expressions. Typically used for cross-column
     * constraints. For single-column checks, prefer the
     * field-level {@link Check @Check} annotation.
     *
     * @return the check constraint definitions
     */
    Check[] checkConstraints() default {};

    /**
     * Fields to index for full-text search.
     *
     * <p>
     * When non-empty, the generator emits a PostgreSQL
     * {@code tsvector} column on the entity table and a runtime
     * Hibernate contributor (in {@code spring-data-filter})
     * registers a {@code GIN} index on that column. The
     * synthetic {@code searchVector} property exposes the
     * {@code MATCHES} operator on the typed
     * {@code {Entity}FilterRequest} record.
     * </p>
     *
     * @return the searchable field names
     */
    String[] searchable() default {};

    /**
     * The database catalog name.
     *
     * @return the catalog, or empty for default
     */
    String catalog() default "";

    /**
     * The database schema name.
     *
     * @return the schema, or empty for default
     */
    String schema() default "";
}
