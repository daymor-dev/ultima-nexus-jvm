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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the statements that come after the tables.
 *
 * <p>
 * Separate from the table tests because the concern is separate: a
 * {@code CREATE TABLE} is self-contained, while a foreign key names another table
 * that the per-entity scripts may not have created yet, and an index has no clause
 * inside {@code CREATE TABLE} at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DdlConstraintsTest {

    /** SQL type for the identifier columns. */
    private static final String UUID = "uuid";

    /** SQL type for textual data. */
    private static final String VARCHAR = "varchar";

    /** The entity simple name used across the fixtures. */
    private static final String COMPANY = "Company";

    /** The table name used across the fixtures. */
    private static final String COMPANIES = "companies";

    /** A camelCase column name used to assert snake-case conversion. */
    private static final String DISPLAY_NAME_FIELD = "displayName";

    /** The display-name index both index tests declare. */
    private static final String DISPLAY_NAME_INDEX = "idx_companies_display_name";

    /** The statement an ordinary display-name index renders to. */
    private static final String DISPLAY_NAME_INDEX_DDL
        = "CREATE INDEX idx_companies_display_name ON companies (display_name);";

    /** A non-nullable column name used across the fixtures. */
    private static final String NAME_FIELD = "name";

    /** A foreign-key column used across the referential fixtures. */
    private static final String OWNER_COLUMN = "owner_id";

    /** The directive the fixtures render under. */
    private static final MigrationDirective DEFAULTS = MigrationDirective.defaults();

    /** The renderer whose table output the constraints sit beside. */
    private final DdlRenderer renderer = new DdlRenderer();

    private static SchemaModel companyModel() {

        return new SchemaModel(COMPANY, COMPANIES, List.of(new SchemaModel.Column("id", UUID, false, true, false),
            new SchemaModel.Column(NAME_FIELD, VARCHAR, false, false, false)), List.of());
    }

    @Test
    void shouldRenderTheReferentialConstraintAsItsOwnStatement() {

        final String ddl = DdlConstraints.foreignKeysFor(List.of(referencingModel(true)), name -> DEFAULTS);

        // Separate from CREATE TABLE, because the per-entity scripts are numbered in no particular
        // order: an inline clause referencing a table created later fails with "relation does not
        // exist", which booting the application caught.
        assertThat(ddl).contains("ALTER TABLE companies ADD CONSTRAINT fk_companies_owner_id FOREIGN KEY (owner_id)"
            + " REFERENCES people (id) ON DELETE SET NULL;");
    }

    @Test
    void shouldKeepTheConstraintOutOfTheCreateTable() {

        final String ddl = renderer.render(referencingModel(true), DEFAULTS, List.of());

        assertThat(ddl).doesNotContain("FOREIGN KEY");
    }

    @Test
    void shouldRestrictDeletingWhatIsStillReferenced() {

        final String ddl = DdlConstraints.foreignKeysFor(List.of(referencingModel(false)), name -> DEFAULTS);

        assertThat(ddl).contains("ON DELETE RESTRICT");
    }

    @Test
    void shouldRenderNoConstraintScriptWhenNothingReferencesAnything() {

        assertThat(DdlConstraints.foreignKeysFor(List.of(companyModel()), name -> DEFAULTS)).isEmpty();
    }

    @Test
    void shouldRenderEachIndexAsItsOwnStatementAfterTheTable() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(DISPLAY_NAME_FIELD, VARCHAR, true, false, false)),
            List.of(), List.of(), List.of(),
            List.of(SchemaModel.Index.of(DISPLAY_NAME_INDEX, List.of(DISPLAY_NAME_FIELD))));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        // SQL has no index clause inside CREATE TABLE, and the column name still has to be the
        // column's, not the field's.
        assertThat(ddl).contains(DISPLAY_NAME_INDEX_DDL).doesNotContain("(displayName)");
        assertThat(ddl.indexOf("CREATE INDEX")).isGreaterThan(ddl.indexOf("CREATE TABLE"));
    }

    // A unique @Index reached the JPA @Table annotation and NOT the migration, so an application whose
    // schema comes from the generated migration -- which is every reactive one -- had the constraint
    // declared and never created. The index is the only form that can carry a predicate, so it cannot be
    // rerouted to a UNIQUE table constraint either.
    @Test
    void shouldRenderTheUniqueIndexWithItsKeyword() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(DISPLAY_NAME_FIELD, VARCHAR, true, false, false)),
            List.of(), List.of(), List.of(),
            List.of(new SchemaModel.Index("uk_companies_display_name", List.of(DISPLAY_NAME_FIELD), true, "")));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains("CREATE UNIQUE INDEX uk_companies_display_name ON companies (display_name);");
    }

    // The pair of predicates a table holding both shared and per-owner rows needs: SQL treats two NULL
    // owners as distinct, so UNIQUE (owner, name) permits any number of shared rows with one name. Only
    // the partial pair says "unique once among the shared, and unique per owner".
    @Test
    void shouldRenderThePredicateOfThePartialIndex() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(DISPLAY_NAME_FIELD, VARCHAR, true, false, false),
                new SchemaModel.Column(OWNER_COLUMN, UUID, true, false, true)),
            List.of(), List.of(), List.of(),
            List.of(
                new SchemaModel.Index("uk_companies_shared_name", List.of(DISPLAY_NAME_FIELD), true,
                    "owner_id IS NULL"),
                new SchemaModel.Index("uk_companies_owner_name", List.of(OWNER_COLUMN, DISPLAY_NAME_FIELD), true,
                    "owner_id IS NOT NULL")));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl)
            .contains(
                "CREATE UNIQUE INDEX uk_companies_shared_name ON companies (display_name) " + "WHERE owner_id IS NULL;")
            .contains("CREATE UNIQUE INDEX uk_companies_owner_name ON companies (owner_id, display_name) "
                + "WHERE owner_id IS NOT NULL;");
    }

    // An ordinary index must keep its exact previous form: a stray WHERE or UNIQUE on an index nothing
    // asked for would change the schema of every existing entity.
    @Test
    void shouldLeaveAnOrdinaryIndexUnchanged() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(DISPLAY_NAME_FIELD, VARCHAR, true, false, false)),
            List.of(), List.of(), List.of(),
            List.of(SchemaModel.Index.of(DISPLAY_NAME_INDEX, List.of(DISPLAY_NAME_FIELD))));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains(DISPLAY_NAME_INDEX_DDL).doesNotContain("UNIQUE INDEX").doesNotContain("WHERE");
    }

    @Test
    void shouldQualifyAnIndexedTableWithTheDirectivesSchema() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(OWNER_COLUMN, UUID, true, false, true)),
            List.of(), List.of(), List.of(),
            List.of(SchemaModel.Index.of("idx_companies_owner_id", List.of(OWNER_COLUMN))));

        final String ddl
            = renderer.render(model, new MigrationDirective(true, null, "", "shop", List.of(), List.of()), List.of());

        assertThat(ddl).contains("ON shop.companies (owner_id)");
    }

    private static SchemaModel referencingModel(final boolean optional) {

        final SchemaModel.OnDelete onDelete;

        if (optional) {

            onDelete = SchemaModel.OnDelete.SET_NULL;
        } else {

            onDelete = SchemaModel.OnDelete.RESTRICT;
        }
        return new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(OWNER_COLUMN, UUID, optional, false, true)),
            List.of(), List.of(), List.of(new SchemaModel.ForeignKey(OWNER_COLUMN, "people", "id", onDelete)),
            List.of());
    }
}
