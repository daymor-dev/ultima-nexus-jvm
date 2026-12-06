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
 * Overrides the per-entity database-migration generation for a single
 * relational entity.
 *
 * <p>
 * Every entity whose resolved persistence backend is relational
 * generates a database migration from its annotations by default —
 * {@link PersistJpa}, {@link PersistJooq}, {@link PersistJdbc} and
 * {@link PersistR2dbc} alike, including an entity that declares no
 * {@code @Persist*} at all and takes the build's default backend. The
 * build-level provider sets the project default format. {@code @GenerateMigration} is the per-entity override:
 * it can exclude an externally-managed table, switch a single table to a
 * different provider, pin its migration version, or add schema and table
 * options — without affecting any other entity.
 * </p>
 *
 * {@snippet :
 * // A view-backed table the framework should not emit DDL for:
 * @PersistJpa
 * @GenerateMigration(enabled = false)
 * public record LegacyView(@Nullable UUID id, String label) {}
 *
 * // A table pinned to a later version, in a dedicated schema, rendered
 * // as a Liquibase changeset while the project default is Flyway:
 * @PersistJpa
 * @GenerateMigration(provider = GenerateMigration.Provider.LIQUIBASE, version = "010", schema = "billing")
 * public record Invoice(@Nullable UUID id, String amount) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    RetiredColumn
 * @see    PersistJpa
 * @see    PersistJooq
 * @see    PersistJdbc
 * @see    PersistR2dbc
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateMigration {

    /**
     * Whether a migration is generated for this entity. Set to
     * {@code false} to exclude a view-backed or externally-managed
     * table from DDL emission; the entity still persists, it simply
     * gets no generated migration.
     *
     * @return {@code true} to generate a migration (the default).
     */
    boolean enabled() default true;

    /**
     * The per-entity migration provider, overriding the build-level
     * default. Defaults to {@link Provider#DEFAULT}, inheriting the
     * project's configured provider.
     *
     * @return the provider for this entity's migration.
     */
    Provider provider() default Provider.DEFAULT;

    /**
     * The pinned migration version prefix (e.g. {@code "010"}), used to
     * order this entity's migration relative to others. Defaults to the
     * empty string, deriving the version from the stable entity order.
     *
     * @return the pinned version prefix, or empty to auto-derive.
     */
    String version() default "";

    /**
     * The target schema for this entity's table. Defaults to the empty
     * string, using the connection's default schema.
     *
     * @return the target schema name, or empty for the default schema.
     */
    String schema() default "";

    /**
     * Extra {@code CREATE TABLE} options appended verbatim to the
     * generated statement (e.g. a tablespace or storage clause).
     * Defaults to none.
     *
     * @return the extra table options.
     */
    String[] tableOptions() default {};

    /**
     * The columns the entity no longer maps and the migration drops, each with the condition that proves its data
     * was migrated first. Defaults to none: a column the entity stops mapping is otherwise refused, never dropped.
     * See {@link RetiredColumn} for the expand/contract steps and the generated guard.
     *
     * @return the retired columns.
     */
    RetiredColumn[] retiredColumns() default {};

    /**
     * The database-migration provider whose file format a generated
     * migration is rendered to.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    enum Provider {

        /** Inherit the build-level provider configured for the project. */
        DEFAULT,

        /** Render a Flyway versioned SQL script for this entity. */
        FLYWAY,

        /** Render a Liquibase changeset for this entity. */
        LIQUIBASE
    }
}
