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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SchemaDocWriter} covering entity accumulation,
 * per-entity and combined file emission, the declared key's column type, and
 * secondary tables.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchemaDocWriterTest {

    /** Resource directory prefix for generated schema docs. */
    private static final String DIR = SchemaDocWriter.SCHEMA_DOC_DIR + "/";

    /** Combined whole-schema Mermaid file path. */
    private static final String SCHEMA_MMD = DIR + "schema.mmd";

    /** Combined whole-schema DBML file path. */
    private static final String SCHEMA_DBML = DIR + "schema.dbml";

    /** Per-entity Company Mermaid file path. */
    private static final String COMPANY_MMD = DIR + "Company.mmd";

    /** Per-entity Company DBML file path. */
    private static final String COMPANY_DBML = DIR + "Company.dbml";

    /** The conventional key column. */
    private static final String ID = "id";

    /** The entity declaring a secondary table. */
    private static final String EMPLOYEE = "Employee";

    /** The secondary table the employee declares. */
    private static final String EMPLOYEE_DETAILS = "employee_details";

    private static SchemaDocWriter withCompanyAndDepartment() {

        final SchemaDocWriter writer = new SchemaDocWriter();
        writer.addEntity(EntityMetadataFixtures.metadata(EntityMetadataFixtures.COMPANY,
            List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD))), List.of());
        writer
            .addEntity(
                EntityMetadataFixtures.metadata(EntityMetadataFixtures.DEPARTMENT, List.of(EntityMetadataFixtures
                    .nullableManyToOne(EntityMetadataFixtures.COMPANY_FIELD, EntityMetadataFixtures.COMPANY))),
                List.of());
        return writer;
    }

    @Test
    void shouldStartEmpty() {

        // Arrange, Act
        final SchemaDocWriter writer = new SchemaDocWriter();

        // Assert
        assertThat(writer.isEmpty()).isTrue();
    }

    @Test
    void shouldSkipFileCreationWhenEmpty() {

        // Arrange
        final SchemaDocWriter writer = new SchemaDocWriter();
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources()).isEmpty();
    }

    @Test
    void shouldWritePerEntityAndCombinedFiles() {

        // Arrange
        final SchemaDocWriter writer = withCompanyAndDepartment();
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources()).containsKeys(COMPANY_MMD, COMPANY_DBML,
            DIR + "Department.mmd", DIR + "Department.dbml", SCHEMA_MMD, SCHEMA_DBML);
    }

    @Test
    void shouldWriteUnderTheSchemaDocDirectory() {

        // Arrange
        final SchemaDocWriter writer = new SchemaDocWriter();
        writer.addEntity(EntityMetadataFixtures.metadata(EntityMetadataFixtures.COMPANY,
            List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD))), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources()).containsKey(SCHEMA_MMD);
    }

    @Test
    void shouldRenderCombinedMermaidWithBothEntities() {

        // Arrange
        final SchemaDocWriter writer = withCompanyAndDepartment();
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        final String combined = environment.recorded().writtenResources().get(SCHEMA_MMD);
        assertThat(combined).contains("COMPANY {")
            .contains("DEPARTMENT {")
            .contains("DEPARTMENT }o--|| COMPANY : company");
    }

    @Test
    void shouldRenderCombinedDbmlWithForeignKeyRef() {

        // Arrange
        final SchemaDocWriter writer = withCompanyAndDepartment();
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        final String combined = environment.recorded().writtenResources().get(SCHEMA_DBML);
        assertThat(combined).contains("Ref: departments.company_id > companys.id");
    }

    @Test
    void shouldDeduplicateReRegisteredEntity() {

        // Arrange
        final SchemaDocWriter writer = new SchemaDocWriter();
        writer.addEntity(EntityMetadataFixtures.metadata(EntityMetadataFixtures.COMPANY,
            List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD))), List.of());
        writer.addEntity(EntityMetadataFixtures.metadata(EntityMetadataFixtures.COMPANY,
            List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD))), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert — one Company pair plus the combined pair, no duplicates
        assertThat(environment.recorded().writtenResources()).containsOnlyKeys(COMPANY_MMD, COMPANY_DBML, SCHEMA_MMD,
            SCHEMA_DBML);
    }

    @Test
    void shouldRejectBlankCombinedBaseName() {

        // Arrange, Act & Assert
        assertThatThrownBy(() -> new SchemaDocWriter(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldNameCombinedFilesAfterCustomBaseName() {

        // Arrange
        final SchemaDocWriter writer = new SchemaDocWriter("schema-crud");
        writer.addEntity(EntityMetadataFixtures.metadata(EntityMetadataFixtures.COMPANY,
            List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD))), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources())
            .containsKeys(DIR + "schema-crud.mmd", DIR + "schema-crud.dbml")
            .doesNotContainKey(SCHEMA_MMD);
    }

    @Test
    void shouldDocumentValueColumnTypeWhenIdIsStronglyTyped() {

        // Arrange
        final SchemaDocWriter writer = new SchemaDocWriter();
        writer.addEntity(EntityMetadataFixtures.metadataKeyedBy(EntityMetadataFixtures.COMPANY,
            List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD)),
            ClassName.get(EntityMetadataFixtures.PACKAGE_NAME, "CompanyId")), List.of(uuidKey(ID)));
        writer
            .addEntity(
                EntityMetadataFixtures.metadata(EntityMetadataFixtures.DEPARTMENT, List.of(EntityMetadataFixtures
                    .nullableManyToOne(EntityMetadataFixtures.COMPANY_FIELD, EntityMetadataFixtures.COMPANY))),
                List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources().get(SCHEMA_DBML))
            .as("the key and the reference to it are typed by the stored value, not the wrapper class")
            .contains("Table companys {\n  id uuid [pk]\n  name varchar [not null]\n}")
            .contains("  company_id uuid\n")
            .doesNotContain("companyid");
    }

    @Test
    void shouldDocumentKeyWithoutGenerationClauseWhenDatabaseGeneratesIt() {

        // Arrange
        final SchemaDocWriter writer = new SchemaDocWriter();
        writer.addEntity(
            EntityMetadataFixtures.metadataKeyedBy(EntityMetadataFixtures.COMPANY, List.of(),
                ClassName.get(Long.class)),
            List.of(new SchemaModel.Column(ID, "bigint generated by default as identity", false, true, false)));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources().get(COMPANY_DBML))
            .isEqualTo("Table companys {\n  id bigint [pk]\n}\n\n");
    }

    @Test
    void shouldDocumentSecondaryTableWithTheOwnerWhenFieldIsRoutedToIt() {

        // Arrange
        final SchemaDocWriter writer = new SchemaDocWriter();
        writer
            .addEntity(
                EntityMetadataFixtures.metadataWithSecondaryTables(EMPLOYEE,
                    List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD),
                        EntityMetadataFixtures.inSecondaryTable("bio", EMPLOYEE_DETAILS)),
                    List.of(new PersistenceConfig.SecondaryTableDefinition(EMPLOYEE_DETAILS, "employee_id"))),
                List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources().get(DIR + EMPLOYEE + ".dbml"))
            .as("the routed column leaves the owner table for the secondary table, keyed by its join column")
            .contains("Table employees {\n  id uuid [pk]\n  name varchar [not null]\n}")
            .contains("Table employee_details {\n  employee_id uuid [pk]\n  bio varchar [not null]\n}");
        assertThat(environment.recorded().writtenResources().get(SCHEMA_DBML)).contains("Table employee_details {");
    }

    private static SchemaModel.Column uuidKey(final String name) {

        return new SchemaModel.Column(name, "uuid", false, true, false);
    }
}
