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
 * Unit tests for {@link DdlRenderer} covering column rendering, the
 * primary-key clause, nullability, and the per-entity schema and
 * table-option overrides.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DdlRendererTest {

    /** SQL type for UUID identifiers. */
    private static final String UUID = "uuid";

    /** SQL type for textual data. */
    private static final String VARCHAR = "varchar";

    /** A camelCase column name used to assert snake-case conversion. */
    private static final String DISPLAY_NAME_FIELD = "displayName";

    /** The expected rendered nullable display-name column clause. */
    private static final String DISPLAY_NAME_COLUMN = "display_name varchar";

    /** The entity simple name used across the fixtures. */
    private static final String COMPANY = "Company";

    /** The table name used across the fixtures. */
    private static final String COMPANIES = "companies";

    /** A non-nullable column name used across the fixtures. */
    private static final String NAME_FIELD = "name";

    /** The keyword a unique-constraint clause is asserted by. */
    private static final String UNIQUE_KEYWORD = "UNIQUE";

    /** The renderer under test. */
    private final DdlRenderer renderer = new DdlRenderer();

    private static SchemaModel companyModel() {

        return new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(NAME_FIELD, VARCHAR, false, false, false),
                new SchemaModel.Column(DISPLAY_NAME_FIELD, VARCHAR, true, false, false)),
            List.of());
    }

    @Test
    void shouldRenderCreateTableWithTableName() {

        final String ddl = renderer.render(companyModel(), MigrationDirective.defaults(), List.of());

        assertThat(ddl).startsWith("CREATE TABLE companies (");
    }

    @Test
    void shouldRenderNotNullColumn() {

        final String ddl = renderer.render(companyModel(), MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains("name varchar not null");
    }

    @Test
    void shouldRenderNullableColumnWithoutNotNull() {

        final String ddl = renderer.render(companyModel(), MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains(DISPLAY_NAME_COLUMN).doesNotContain(DISPLAY_NAME_COLUMN + " not null");
    }

    @Test
    void shouldConvertCamelCaseColumnNamesToSnakeCase() {

        final String ddl = renderer.render(companyModel(), MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains(DISPLAY_NAME_COLUMN).doesNotContain(DISPLAY_NAME_FIELD);
    }

    @Test
    void shouldRenderPrimaryKeyClause() {

        final String ddl = renderer.render(companyModel(), MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains("PRIMARY KEY (id)");
    }

    @Test
    void shouldEndWithSemicolon() {

        final String ddl = renderer.render(companyModel(), MigrationDirective.defaults(), List.of());

        assertThat(ddl).endsWith(";\n");
    }

    @Test
    void shouldQualifyTableWithSchemaWhenDirectiveNamesSchema() {

        final MigrationDirective directive = new MigrationDirective(true, null, "", "billing", List.of(), List.of());

        final String ddl = renderer.render(companyModel(), directive, List.of());

        assertThat(ddl).startsWith("CREATE TABLE billing.companies (");
    }

    @Test
    void shouldAppendTableOptionsWhenDirectiveProvidesThem() {

        final MigrationDirective directive
            = new MigrationDirective(true, null, "", "", List.of("WITH (fillfactor=70)"), List.of());

        final String ddl = renderer.render(companyModel(), directive, List.of());

        assertThat(ddl).contains(") WITH (fillfactor=70);");
    }

    @Test
    void shouldAppendSpecialColumnsAfterDeclaredColumns() {

        final List<SpecialColumn> special = List.of(new SpecialColumn("version", "bigint", false),
            new SpecialColumn("created_at", "timestamptz", true));

        final String ddl = renderer.render(companyModel(), MigrationDirective.defaults(), special);

        assertThat(ddl).contains("version bigint not null")
            .contains("created_at timestamptz")
            .doesNotContain("created_at timestamptz not null");
    }

    @Test
    void shouldRenderUnnamedUniqueConstraint() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(NAME_FIELD, VARCHAR, false, false, false)),
            List.of(), List.of(new SchemaModel.UniqueConstraint("", List.of(NAME_FIELD))));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains("UNIQUE (name)");
    }

    @Test
    void shouldCloseThePrimaryKeyClauseBeforeUniqueConstraint() {

        // A `contains` assertion passes even when the clause lands inside the
        // primary-key parenthesis, which is invalid SQL — so assert the whole
        // statement.
        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(NAME_FIELD, VARCHAR, false, false, false)),
            List.of(), List.of(new SchemaModel.UniqueConstraint("", List.of(NAME_FIELD))));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).isEqualTo("""
                                  CREATE TABLE companies (
                                    id uuid not null,
                                    name varchar not null,
                                    PRIMARY KEY (id),
                                    UNIQUE (name)
                                  );
                                  """);
    }

    @Test
    void shouldCloseThePrimaryKeyClauseWhenNoUniqueConstraintFollows() {

        final SchemaModel model
            = new SchemaModel(COMPANY, COMPANIES, List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(NAME_FIELD, VARCHAR, false, false, false)), List.of());

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).isEqualTo("""
                                  CREATE TABLE companies (
                                    id uuid not null,
                                    name varchar not null,
                                    PRIMARY KEY (id)
                                  );
                                  """);
    }

    @Test
    void shouldRenderNamedUniqueConstraint() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(NAME_FIELD, VARCHAR, false, false, false)),
            List.of(), List.of(new SchemaModel.UniqueConstraint("uk_company_name", List.of(NAME_FIELD))));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains("CONSTRAINT uk_company_name UNIQUE (name)");
    }

    @Test
    void shouldRenderCompositeUniqueConstraintInDeclaredOrder() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(NAME_FIELD, VARCHAR, false, false, false),
                new SchemaModel.Column(DISPLAY_NAME_FIELD, VARCHAR, true, false, false)),
            List.of(), List.of(new SchemaModel.UniqueConstraint("", List.of(NAME_FIELD, DISPLAY_NAME_FIELD))));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains("UNIQUE (name, display_name)");
    }

    @Test
    void shouldRenderUniqueConstraintColumnInSnakeCase() {

        final SchemaModel model = new SchemaModel(COMPANY, COMPANIES,
            List.of(new SchemaModel.Column("id", UUID, false, true, false),
                new SchemaModel.Column(DISPLAY_NAME_FIELD, VARCHAR, false, false, false)),
            List.of(), List.of(new SchemaModel.UniqueConstraint("", List.of(DISPLAY_NAME_FIELD))));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).contains("UNIQUE (display_name)");
    }

    @Test
    void shouldRenderNoUniqueClauseWhenNoneDeclared() {

        final String ddl = renderer.render(companyModel(), MigrationDirective.defaults(), List.of());

        assertThat(ddl).doesNotContain(UNIQUE_KEYWORD);
    }

    @Test
    void shouldSkipUniqueConstraintWithNoColumns() {

        final SchemaModel model
            = new SchemaModel(COMPANY, COMPANIES, List.of(new SchemaModel.Column("id", UUID, false, true, false)),
                List.of(), List.of(new SchemaModel.UniqueConstraint("uk_empty", List.of())));

        final String ddl = renderer.render(model, MigrationDirective.defaults(), List.of());

        assertThat(ddl).doesNotContain(UNIQUE_KEYWORD);
    }

    @Test
    void shouldOmitPrimaryKeyClauseWhenNoColumnIsKey() {

        // Arrange
        final SchemaModel bag = new SchemaModel("CompanyAliasesCollection", "company_aliases",
            List.of(new SchemaModel.Column("company_id", UUID, false, false, true),
                new SchemaModel.Column("alias", VARCHAR, false, false, false)),
            List.of());

        // Act
        final String ddl = renderer.render(bag, MigrationDirective.defaults(), List.of());

        // Assert
        assertThat(ddl).isEqualTo("""
                                  CREATE TABLE company_aliases (
                                    company_id uuid not null,
                                    alias varchar not null
                                  );
                                  """);
    }
}
