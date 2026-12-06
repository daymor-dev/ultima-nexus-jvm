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

import java.util.Locale;

/**
 * The database-migration provider whose file format a generated
 * migration is rendered to.
 *
 * <p>
 * The enum is the framework's own backend-neutral selector — it is not
 * a Flyway or Liquibase type and carries no vendor dependency, so it
 * stays within the {@code processor-java-common} layering contract.
 * The build-level provider is the project default; a per-entity
 * {@code @GenerateMigration(provider = ...)} overrides it for a single
 * table.
 * </p>
 *
 * {@snippet :
 *
 * MigrationProvider provider = MigrationProvider.fromOption("liquibase");
 *
 * boolean versioned = provider == MigrationProvider.FLYWAY;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum MigrationProvider {

    /**
     * Versioned SQL scripts (e.g. {@code V001__create_company.sql})
     * consumed by Flyway. The framework's default: a framework that
     * generates SQL fits Flyway's "you know SQL, write SQL" model
     * directly.
     */
    FLYWAY,

    /**
     * A Liquibase changelog with one formatted-SQL changeset per table,
     * for projects that prefer Liquibase's changelog abstraction and
     * rollback semantics.
     */
    LIQUIBASE;

    /** The Liquibase build-option token. */
    private static final String LIQUIBASE_OPTION = "liquibase";

    /**
     * Resolves a provider from a build-option token, defaulting to
     * {@link #FLYWAY} for an unrecognised or blank value so an
     * unfamiliar token never fails the build.
     *
     * @param  option the lower-case provider token (e.g.
     *                {@code "flyway"} or {@code "liquibase"}); may be
     *                blank
     * @return        the matching provider, or {@link #FLYWAY} when the
     *                token is blank or unrecognised
     */
    public static MigrationProvider fromOption(final String option) {

        final String normalized = option.trim().toLowerCase(Locale.ROOT);

        if (LIQUIBASE_OPTION.equals(normalized)) {

            return LIQUIBASE;
        }
        return FLYWAY;
    }
}
