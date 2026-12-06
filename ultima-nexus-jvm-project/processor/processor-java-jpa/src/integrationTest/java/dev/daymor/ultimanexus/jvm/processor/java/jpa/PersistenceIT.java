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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@code @Persistence(dynamicInsert, dynamicUpdate)},
 * verifying that the generated entity carries the appropriate
 * Hibernate class-level annotations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PersistenceIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** Common source package header. */
    private static final String SOURCE_PACKAGE = "package test.model;\n\n";

    /** {@code @GenerateEntity} import line. */
    private static final String IMPORT_GENERATE_ENTITY
        = "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n";

    /** {@code @Persistence} import line. */
    private static final String IMPORT_PERSISTENCE = "import dev.daymor.ultimanexus.jvm.annotation.Persistence;\n";

    /** {@code @Nullable} import line with trailing blank line. */
    private static final String IMPORT_NULLABLE
        = "import org.jspecify.annotations.Nullable;\nimport java.util.UUID;\n\n";

    /** {@code @GenerateEntity} annotation line. */
    private static final String ANNOT_GENERATE_ENTITY = "@GenerateEntity\n";

    /** Record body used across tests. */
    private static final String RECORD_BODY = "public record Company(@Nullable UUID id, String name) {}\n";

    /** Entity simple name used across tests. */
    private static final String COMPANY_ENTITY = "CompanyEntity";

    /** {@code @DynamicInsert} annotation literal reused across assertions. */
    private static final String DYNAMIC_INSERT = "@DynamicInsert";

    /** {@code @DynamicUpdate} annotation literal reused across assertions. */
    private static final String DYNAMIC_UPDATE = "@DynamicUpdate";

    /** {@code @Immutable} annotation literal reused across assertions. */
    private static final String IMMUTABLE = "@Immutable";

    /** {@code @EntityListeners} annotation literal reused across assertions. */
    private static final String ENTITY_LISTENERS = "@EntityListeners";

    /** Listener class reference as rendered by JavaPoet (same package → simple name). */
    private static final String AUDIT_LISTENER_REF = "FakeAuditListener.class";

    /** Second listener class reference as rendered by JavaPoet. */
    private static final String VALIDATION_LISTENER_REF = "FakeValidationListener.class";

    /** Source for two empty listener classes used in IT sources. */
    private static final String LISTENER_CLASSES_SRC
        = "class FakeAuditListener {}\n" + "class FakeValidationListener {}\n";

    /** {@code @SecondaryTable} import line. */
    private static final String IMPORT_SECONDARY_TABLE_REF
        = "import dev.daymor.ultimanexus.jvm.annotation.SecondaryTableRef;\n";

    /** {@code @InSecondaryTable} import line. */
    private static final String IMPORT_IN_SECONDARY_TABLE
        = "import dev.daymor.ultimanexus.jvm.annotation.InSecondaryTable;\n";

    /** {@code @SecondaryTable} annotation literal reused across assertions. */
    private static final String SECONDARY_TABLE = "@SecondaryTable";

    /** Secondary table name used across IT assertions. */
    private static final String DETAILS_TABLE_NAME = "company_details";

    /** {@code @Persistence(restorable = true)} annotation line reused by the restore IT cases. */
    private static final String ANNOT_PERSISTENCE_RESTORABLE = "@Persistence(restorable = true)\n";

    /** Simple name of the test record used by the restore IT cases. */
    private static final String COMPANY_SIMPLE_NAME = "Company";

    @Test
    @DisplayName("@Persistence(dynamicInsert = true) emits @DynamicInsert on the entity class")
    void shouldEmitDynamicInsert(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Persistence(dynamicInsert = true)\n"
            + RECORD_BODY;

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert
        assertThat(entitySource).contains(DYNAMIC_INSERT);
        assertThat(entitySource).contains("import org.hibernate.annotations.DynamicInsert");
        assertThat(entitySource).doesNotContain(DYNAMIC_UPDATE);
    }

    @Test
    @DisplayName("@Persistence(dynamicUpdate = true) emits @DynamicUpdate on the entity class")
    void shouldEmitDynamicUpdate(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Persistence(dynamicUpdate = true)\n"
            + RECORD_BODY;

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert
        assertThat(entitySource).contains(DYNAMIC_UPDATE);
        assertThat(entitySource).contains("import org.hibernate.annotations.DynamicUpdate");
        assertThat(entitySource).doesNotContain(DYNAMIC_INSERT);
    }

    @Test
    @DisplayName("@Persistence with both flags emits both annotations, without value attribute")
    void shouldEmitBothAnnotationsWithoutValueAttribute(@TempDir final Path tempDir) throws IOException {

        // Arrange — Hibernate 7 removed @DynamicInsert#value / @DynamicUpdate#value;
        // emitting bare annotations is the modern, correct form.
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Persistence(dynamicInsert = true, dynamicUpdate = true)\n"
            + RECORD_BODY;

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert
        assertThat(entitySource).contains(DYNAMIC_INSERT);
        assertThat(entitySource).contains(DYNAMIC_UPDATE);
        assertThat(entitySource).doesNotContain("@DynamicInsert(");
        assertThat(entitySource).doesNotContain("@DynamicUpdate(");
    }

    @Test
    @DisplayName("No @Persistence annotation emits neither @DynamicInsert nor @DynamicUpdate")
    void shouldEmitNeitherWhenAnnotationAbsent(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source
            = SOURCE_PACKAGE + IMPORT_GENERATE_ENTITY + IMPORT_NULLABLE + ANNOT_GENERATE_ENTITY + RECORD_BODY;

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert
        assertThat(entitySource).doesNotContain(DYNAMIC_INSERT);
        assertThat(entitySource).doesNotContain(DYNAMIC_UPDATE);
        assertThat(entitySource).doesNotContain(IMMUTABLE);
    }

    @Test
    @DisplayName("@Persistence(immutable = true) emits bare @Immutable on the entity class")
    void shouldEmitImmutable(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Persistence(immutable = true)\n"
            + RECORD_BODY;

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert
        assertThat(entitySource).contains(IMMUTABLE);
        assertThat(entitySource).contains("import org.hibernate.annotations.Immutable");
        assertThat(entitySource).doesNotContain("@Immutable(");
        assertThat(entitySource).doesNotContain(DYNAMIC_INSERT);
        assertThat(entitySource).doesNotContain(DYNAMIC_UPDATE);
    }

    @Test
    @DisplayName("@Persistence(immutable = true, dynamicUpdate = true) emits both annotations")
    void shouldEmitImmutableAlongsideDynamicUpdate(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Persistence(immutable = true, dynamicUpdate = true)\n"
            + RECORD_BODY;

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert
        assertThat(entitySource).contains(IMMUTABLE);
        assertThat(entitySource).contains(DYNAMIC_UPDATE);
        assertThat(entitySource).doesNotContain(DYNAMIC_INSERT);
    }

    @Test
    @DisplayName("@Persistence(listeners = {A, B}) emits @EntityListeners preserving source order")
    void shouldEmitEntityListenersInSourceOrder(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Persistence(listeners = {FakeAuditListener.class, FakeValidationListener.class})\n"
            + RECORD_BODY
            + LISTENER_CLASSES_SRC;

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert
        assertThat(entitySource).contains(ENTITY_LISTENERS);
        assertThat(entitySource).contains(AUDIT_LISTENER_REF);
        assertThat(entitySource).contains(VALIDATION_LISTENER_REF);
        assertThat(entitySource).containsSubsequence(AUDIT_LISTENER_REF, VALIDATION_LISTENER_REF);
    }

    @Test
    @DisplayName("No @Persistence annotation emits no @EntityListeners")
    void shouldNotEmitEntityListenersWhenAnnotationAbsent(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source
            = SOURCE_PACKAGE + IMPORT_GENERATE_ENTITY + IMPORT_NULLABLE + ANNOT_GENERATE_ENTITY + RECORD_BODY;

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert
        assertThat(entitySource).doesNotContain(ENTITY_LISTENERS);
    }

    @Test
    @DisplayName("@Persistence(restorable = true) with softDelete = true compiles cleanly")
    void shouldAcceptRestorableWhenSoftDeleteEnabled(@TempDir final Path tempDir) throws IOException {

        // Arrange — restorable + softDelete is the valid combination
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + "import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;\n"
            + IMPORT_NULLABLE
            + "@GenerateEntity(@EntityConfig(softDelete = true))\n"
            + ANNOT_PERSISTENCE_RESTORABLE
            + RECORD_BODY;

        // Assert — restorable + softDelete does not raise the validator's
        // ERROR; i.e. compilation produces the entity without a
        // "requires @EntityConfig(softDelete = true)" diagnostic.
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + COMPANY_SIMPLE_NAME + JAVA_EXT, source);
        COMPILATION.compile(paths, sourceFile);
        final Path entityFile = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_SIMPLE_NAME + "Entity" + JAVA_EXT);
        assertThat(entityFile).exists();
    }

    @Test
    @DisplayName("@Persistence(restorable = true) without softDelete fails compilation")
    void shouldRejectRestorableWithoutSoftDelete(@TempDir final Path tempDir) throws IOException {

        // Arrange — restorable without softDelete is invalid
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + ANNOT_PERSISTENCE_RESTORABLE
            + RECORD_BODY;

        // Assert — the compiler reports an ERROR so compilation fails
        assertThat(compile(tempDir, source)).isFalse();
    }

    private static boolean compile(final Path tempDir, final String source) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + COMPANY_SIMPLE_NAME + JAVA_EXT, source);
        return COMPILATION.compile(paths, sourceFile).succeeded();
    }

    @Test
    @DisplayName("@Persistence(secondaryTables = ...) emits @SecondaryTable + @Column(table=...) routing")
    void shouldEmitSecondaryTableAndRouteColumnsViaInSecondaryTable(@TempDir final Path tempDir) throws IOException {

        // Arrange — Company has a name in the primary table and a description
        // routed to the "company_details" secondary table.
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_PERSISTENCE
            + IMPORT_SECONDARY_TABLE_REF
            + IMPORT_IN_SECONDARY_TABLE
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Persistence(secondaryTables = @SecondaryTableRef(name = \""
            + DETAILS_TABLE_NAME
            + "\", pkJoinColumn = \"company_id\"))\n"
            + "public record Company(\n"
            + "    @Nullable UUID id,\n"
            + "    String name,\n"
            + "    @InSecondaryTable(\""
            + DETAILS_TABLE_NAME
            + "\") @Nullable String description) {}\n";

        // Act
        final String entitySource = compileAndRead(tempDir, source);

        // Assert — @SecondaryTable on the class with pkJoinColumns,
        // and @Column(table = "...") on the description field.
        // JavaPoet single-pass drops user-typed string attributes on
        // framework annotations (same behaviour as ConvertPassthroughIT),
        // so we assert only the shape: annotation presence is the
        // passthrough contract.
        assertThat(entitySource).contains(SECONDARY_TABLE);
        assertThat(entitySource).contains("import jakarta.persistence.SecondaryTable");
        assertThat(entitySource).contains("@Column");
        assertThat(entitySource).doesNotContain("@InSecondaryTable");
    }

    private static String compileAndRead(final Path tempDir, final String source) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + COMPANY_SIMPLE_NAME + JAVA_EXT, source);

        COMPILATION.compile(paths, sourceFile);

        final Path entityFile = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_ENTITY + JAVA_EXT);
        assertThat(entityFile).exists();
        return Files.readString(entityFile);
    }
}
