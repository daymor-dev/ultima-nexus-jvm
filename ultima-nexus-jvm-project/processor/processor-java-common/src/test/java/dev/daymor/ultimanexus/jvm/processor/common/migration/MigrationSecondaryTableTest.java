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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SecondaryTables;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the secondary tables {@link MigrationWriter} creates: a
 * field routed by {@code @InSecondaryTable} leaves the owner table for a
 * table keyed by the declared join column, which references the owner row.
 * Each case asserts the complete emitted scripts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationSecondaryTableTest {

    /** The mapping of a backend adding nothing beyond the declared columns. */
    private static final RelationalMapping NO_MAPPING = RelationalMapping.of(List.of(), List.of());

    /** The Flyway script directory prefix. */
    private static final String FLYWAY = MigrationWriter.FLYWAY_DIR + '/';

    /** The entity declaring the secondary table. */
    private static final String EMPLOYEE = "Employee";

    /** The field kept in the owner table. */
    private static final String NAME = "name";

    /** The field routed to the secondary table. */
    private static final String BIO = "bio";

    /** The declared secondary table. */
    private static final String DETAILS = "employee_details";

    /** The owner table's script. */
    private static final String OWNER_SCRIPT = FLYWAY + "V001__create_employees.sql";

    /** The secondary table's script. */
    private static final String DETAILS_SCRIPT = FLYWAY + "V002__create_employee_details.sql";

    /** The constraints script following the owner and secondary tables. */
    private static final String CONSTRAINTS_SCRIPT = FLYWAY + "V003__add_foreign_keys.sql";

    /** The owner table once the routed column has left it. */
    private static final String OWNER_TABLE = """
                                              CREATE TABLE employees (
                                                id uuid not null,
                                                name varchar not null,
                                                PRIMARY KEY (id)
                                              );
                                              """;

    @Test
    void shouldMoveColumnToSecondaryTableKeyedByJoinColumnWhenFieldIsInSecondaryTable() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        add(writer, MigrationFixtures.withSecondaryTable(EMPLOYEE, NAME, BIO, DETAILS,
            new PersistenceConfig.SecondaryTableDefinition(DETAILS, "employee_id")));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(OWNER_SCRIPT, DETAILS_SCRIPT, CONSTRAINTS_SCRIPT);
        assertThat(scripts.get(OWNER_SCRIPT)).isEqualTo(OWNER_TABLE);
        assertThat(scripts.get(DETAILS_SCRIPT)).isEqualTo("""
                                                          CREATE TABLE employee_details (
                                                            employee_id uuid not null,
                                                            bio varchar not null,
                                                            PRIMARY KEY (employee_id)
                                                          );
                                                          """);
        assertThat(scripts.get(CONSTRAINTS_SCRIPT))
            .isEqualTo("""
                       ALTER TABLE employee_details ADD CONSTRAINT fk_employee_details_employee_id \
                       FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE;
                       """);
    }

    @Test
    void shouldKeySecondaryTableByOwnerKeyColumnWhenJoinColumnIsNotDeclared() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        add(writer, MigrationFixtures.withSecondaryTable(EMPLOYEE, NAME, BIO, DETAILS,
            new PersistenceConfig.SecondaryTableDefinition(DETAILS, "")));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(OWNER_SCRIPT, DETAILS_SCRIPT, CONSTRAINTS_SCRIPT);
        assertThat(scripts.get(OWNER_SCRIPT)).isEqualTo(OWNER_TABLE);
        assertThat(scripts.get(DETAILS_SCRIPT)).isEqualTo("""
                                                          CREATE TABLE employee_details (
                                                            id uuid not null,
                                                            bio varchar not null,
                                                            PRIMARY KEY (id)
                                                          );
                                                          """);
        assertThat(scripts.get(CONSTRAINTS_SCRIPT))
            .isEqualTo("""
                       ALTER TABLE employee_details ADD CONSTRAINT fk_employee_details_id \
                       FOREIGN KEY (id) REFERENCES employees (id) ON DELETE CASCADE;
                       """);
    }

    @Test
    void shouldKeepColumnInOwnerTableWhenEntityDeclaresNoSecondaryTable() {

        // Arrange
        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        add(writer, MigrationFixtures.withSecondaryTable(EMPLOYEE, NAME, BIO, DETAILS));

        // Act
        final Map<String, String> scripts = write(writer);

        // Assert
        assertThat(scripts).containsOnlyKeys(OWNER_SCRIPT);
        assertThat(scripts.get(OWNER_SCRIPT)).isEqualTo("""
                                                        CREATE TABLE employees (
                                                          id uuid not null,
                                                          name varchar not null,
                                                          bio varchar not null,
                                                          PRIMARY KEY (id)
                                                        );
                                                        """);
    }

    @Test
    void shouldNameSecondaryTableEntryAfterOwnerAndTableWhenKeyingItsDirective() {

        // Arrange
        final PersistenceConfig.SecondaryTableDefinition definition
            = new PersistenceConfig.SecondaryTableDefinition(DETAILS, "");

        // Act
        final String entityName = SecondaryTables.entityName(EMPLOYEE, definition);

        // Assert
        assertThat(entityName).isEqualTo("EmployeeEmployeeDetailsSecondaryTable");
    }

    private static void add(final MigrationWriter writer, final EntityMetadata entity) {

        writer.addEntity(entity, MigrationDirective.defaults(), NO_MAPPING);
    }

    private static Map<String, String> write(final MigrationWriter writer) {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        writer.writeIfNotEmpty(environment);
        return environment.recorded().writtenResources();
    }
}
