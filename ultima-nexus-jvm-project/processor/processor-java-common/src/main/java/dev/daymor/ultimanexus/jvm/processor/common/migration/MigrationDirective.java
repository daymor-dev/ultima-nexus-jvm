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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * A backend-neutral resolution of an entity's {@code @GenerateMigration}
 * annotation — the per-entity override of the build-level migration
 * defaults.
 *
 * <p>
 * The directive carries the framework's own {@link MigrationProvider}
 * (or {@code null} to inherit the build-level provider) and never any
 * Flyway or Liquibase type, so reading it stays within the
 * {@code processor-java-common} layering contract. When an entity
 * carries no {@code @GenerateMigration}, {@link #defaults()} supplies
 * the inherit-everything directive.
 * </p>
 *
 * {@snippet :
 *
 * MigrationDirective directive = MigrationDirective.defaults();
 *
 * MigrationProvider effective = directive.resolveProvider(MigrationProvider.FLYWAY);
 * }
 *
 * @param  enabled        whether a migration is emitted for this entity;
 *                        {@code false} excludes a view-backed or
 *                        externally-managed table from DDL emission
 * @param  provider       the per-entity provider override, or
 *                        {@code null} to inherit the build-level provider
 * @param  version        the pinned migration version prefix (e.g.
 *                        {@code "010"}), or empty to derive it from the
 *                        stable entity order
 * @param  schema         the target schema name, or empty for the default
 *                        schema
 * @param  tableOptions   extra {@code CREATE TABLE} options appended
 *                        verbatim; never {@code null}
 * @param  retiredColumns the columns the entity no longer maps and the migration drops, each with the condition
 *                        proving its data was migrated; never {@code null}
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record MigrationDirective(
    boolean enabled, @Nullable MigrationProvider provider, String version, String schema, List<String> tableOptions,
    List<ColumnRetirementSpec> retiredColumns) {

    /**
     * Creates a directive with a defensive, order-preserving copy of
     * the table-options list.
     *
     * @param enabled        whether a migration is emitted
     * @param provider       the provider override, or {@code null}
     * @param version        the pinned version prefix, or empty
     * @param schema         the target schema, or empty
     * @param tableOptions   the extra {@code CREATE TABLE} options
     * @param retiredColumns the columns the entity no longer maps and the migration drops
     */
    public MigrationDirective {

        tableOptions = Collections.unmodifiableList(new ArrayList<>(tableOptions));
        retiredColumns = Collections.unmodifiableList(new ArrayList<>(retiredColumns));
    }

    /**
     * Returns the inherit-everything directive used when an entity
     * carries no {@code @GenerateMigration}: enabled, no provider
     * override, no version pin, default schema, no extra options.
     *
     * @return the default directive
     */
    public static MigrationDirective defaults() {

        return new MigrationDirective(true, null, "", "", List.of(), List.of());
    }

    /**
     * Returns the directive a table generated alongside this entity — an
     * attachment, join, or collection table — inherits from it.
     *
     * <p>
     * Such a table lives in the entity's schema, under the entity's provider,
     * and is emitted only when the entity's is. It does not take the entity's
     * pinned version, which would give two scripts the same version and make
     * Flyway refuse both, nor the entity's table options, which describe the
     * entity's own storage rather than every table beside it.
     * </p>
     *
     * {@snippet :
     *
     * MigrationDirective joinTable = companyDirective.forDependentTable();
     * }
     *
     * @return the dependent table's directive
     */
    public MigrationDirective forDependentTable() {

        return new MigrationDirective(enabled, provider, "", schema, List.of(), List.of());
    }

    /**
     * Resolves the effective provider for this entity, applying the
     * per-entity override when present and otherwise inheriting the
     * build-level default.
     *
     * @param  buildDefault the build-level provider
     * @return              the per-entity override when set, otherwise
     *                      {@code buildDefault}
     */
    public MigrationProvider resolveProvider(final MigrationProvider buildDefault) {

        if (provider == null) {

            return buildDefault;
        }
        return provider;
    }
}
