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
 * Integration tests for {@code @Id(stronglyTyped = true)} and
 * the zero-annotation 1-component-record auto-detection path,
 * verifying that the embeddable wrapper and the optional domain
 * record are generated, and the entity uses {@code @EmbeddedId}.
 *
 * <p>
 * Downstream compilation of generated files is not asserted
 * (JPA/Hibernate/jspecify are not on the processor-java IT
 * classpath), so these tests assert only on the content of the
 * emitted sources, following the same pattern as
 * {@link CompositeKeyIT}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StronglyTypedIdIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** Common source header lines shared by all entity fixtures. */
    private static final String SOURCE_PACKAGE = "package test.model;\n\n";

    /** {@code @GenerateEntity} import line. */
    private static final String IMPORT_GENERATE_ENTITY
        = "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n";

    /** {@code @Id} import line. */
    private static final String IMPORT_ID = "import dev.daymor.ultimanexus.jvm.annotation.Id;\n";

    /** {@code @Nullable} import line with trailing blank line. */
    private static final String IMPORT_NULLABLE = "import org.jspecify.annotations.Nullable;\n\n";

    /** {@code @GenerateEntity} annotation line. */
    private static final String ANNOT_GENERATE_ENTITY = "@GenerateEntity\n";

    /** Simple name of the entity used across tests. */
    private static final String COMPANY = "Company";

    /** Simple name of the domain id record used across tests. */
    private static final String COMPANY_ID = "CompanyId";

    /** Simple name of the JPA embeddable wrapper used across tests. */
    private static final String COMPANY_ID_EMBEDDABLE = "CompanyIdEmbeddable";

    /** Simple name of the generated entity class used across tests. */
    private static final String COMPANY_ENTITY = "CompanyEntity";

    /** Record-declaration prefix reused to keep duplicated literals down. */
    private static final String PUBLIC_RECORD = "public record ";

    /** {@code @Embeddable} literal. */
    private static final String EMBEDDABLE = "@Embeddable";

    /** {@code @EmbeddedId} literal. */
    private static final String EMBEDDED_ID = "@EmbeddedId";

    /** {@code @GeneratedValue} literal asserted absent on the inner @EmbeddedId column. */
    private static final String GENERATED_VALUE = "@GeneratedValue";

    /** {@code record CompanyIdEmbeddable} literal — the wrapper is emitted as an {@code @Embeddable} record. */
    private static final String CLASS_COMPANY_ID_EMBEDDABLE = "record " + COMPANY_ID_EMBEDDABLE;

    @Test
    @DisplayName("Explicit @Id(stronglyTyped = true) emits domain record + embeddable + entity with @EmbeddedId")
    void shouldGenerateDomainRecordAndEmbeddableForExplicitFlag(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PACKAGE
            + "import java.util.UUID;\n"
            + IMPORT_GENERATE_ENTITY
            + IMPORT_ID
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Id(stronglyTyped = true)\n"
            + PUBLIC_RECORD
            + COMPANY
            + "(@Nullable UUID id, String name) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + COMPANY + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert — domain record generated
        final Path domainRecordFile = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_ID + JAVA_EXT);
        assertThat(domainRecordFile).exists();
        final String domainSource = Files.readString(domainRecordFile);
        assertThat(domainSource).contains(PUBLIC_RECORD + COMPANY_ID + "(java.util.UUID value) {}");
        assertThat(domainSource).doesNotContain(EMBEDDABLE);

        // Assert — embeddable wrapper generated
        final Path embeddableFile = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_ID_EMBEDDABLE + JAVA_EXT);
        assertThat(embeddableFile).exists();
        final String embeddableSource = Files.readString(embeddableFile);
        assertThat(embeddableSource).contains(EMBEDDABLE);
        assertThat(embeddableSource).contains(CLASS_COMPANY_ID_EMBEDDABLE);
        assertThat(embeddableSource).doesNotContain(GENERATED_VALUE);
        assertThat(embeddableSource).doesNotContain("@UuidGenerator");

        // Assert — entity uses @EmbeddedId pointing at the wrapper
        final Path entityFile = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_ENTITY + JAVA_EXT);
        assertThat(entityFile).exists();
        final String entitySource = Files.readString(entityFile);
        assertThat(entitySource).contains(EMBEDDED_ID);
        assertThat(entitySource).contains(COMPANY_ID_EMBEDDABLE);
    }

    @Test
    @DisplayName("Zero-annotation 1-component record id emits only the embeddable wrapper and entity")
    void shouldAutoDetectUserRecord(@TempDir final Path tempDir) throws IOException {

        // Arrange — the user's CompanyId record sits beside the @GenerateEntity record.
        final String idSource
            = SOURCE_PACKAGE + "import java.util.UUID;\n\n" + PUBLIC_RECORD + COMPANY_ID + "(UUID value) {}\n";
        final String entitySource = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + PUBLIC_RECORD
            + COMPANY
            + "(@Nullable "
            + COMPANY_ID
            + " id, String name) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + COMPANY_ID + JAVA_EXT, idSource);
        final Path entityFile = paths.writeSource(PACKAGE_PATH + COMPANY + JAVA_EXT, entitySource);

        // Act — compile the entity; the processor resolves CompanyId via SOURCE_PATH.
        COMPILATION.compile(paths, entityFile);

        // Assert — framework did NOT regenerate the user's CompanyId
        final Path regeneratedDomain = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_ID + JAVA_EXT);
        assertThat(regeneratedDomain).doesNotExist();

        // Assert — embeddable wrapper generated
        final Path embeddableFile = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_ID_EMBEDDABLE + JAVA_EXT);
        assertThat(embeddableFile).exists();
        final String embeddableSource = Files.readString(embeddableFile);
        assertThat(embeddableSource).contains(EMBEDDABLE);
        assertThat(embeddableSource).contains(CLASS_COMPANY_ID_EMBEDDABLE);

        // Assert — entity uses @EmbeddedId pointing at the wrapper
        final Path generatedEntityFile = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_ENTITY + JAVA_EXT);
        assertThat(generatedEntityFile).exists();
        final String entityGenerated = Files.readString(generatedEntityFile);
        assertThat(entityGenerated).contains(EMBEDDED_ID);
        assertThat(entityGenerated).contains(COMPANY_ID_EMBEDDABLE);
    }

    @Test
    @DisplayName("Explicit @Id(stronglyTyped = true) with a column-name override applies it to the inner column")
    void shouldApplyColumnNameOverrideToInnerField(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PACKAGE
            + IMPORT_GENERATE_ENTITY
            + IMPORT_ID
            + IMPORT_NULLABLE
            + ANNOT_GENERATE_ENTITY
            + "@Id(stronglyTyped = true, columnName = \"company_ref\")\n"
            + PUBLIC_RECORD
            + COMPANY
            + "(@Nullable Long id, String name) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + COMPANY + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert — the inner @EmbeddedId column is assigned, not
        // generated: the column name applies but no id-generation
        // annotation is emitted.
        final Path embeddableFile = paths.generatedDir().resolve(PACKAGE_PATH + COMPANY_ID_EMBEDDABLE + JAVA_EXT);
        assertThat(embeddableFile).exists();
        final String embeddableSource = Files.readString(embeddableFile);
        assertThat(embeddableSource).contains("company_ref");
        assertThat(embeddableSource).doesNotContain(GENERATED_VALUE);
        assertThat(embeddableSource).doesNotContain("@SequenceGenerator");
    }
}
