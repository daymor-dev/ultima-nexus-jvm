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
 * Integration tests for {@code @Schema} annotation processing,
 * verifying that indexes and unique constraints are emitted on
 * the generated entity's {@code @Table} annotation, and that a
 * full-text search declaration maps a read-only {@code tsvector}
 * column whose generation expression is left to the migration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchemaIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** Common source header for schema tests. */
    private static final String SOURCE_HEADER = "package test.model;\n\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Schema;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Searchable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Index;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.UniqueConstraint;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n"
        + "@GenerateEntity\n";

    /** {@code getTitle()} method declaration fragment for FTS test sources. */
    private static final String GET_TITLE_FRAGMENT = "    @Nullable String getTitle();\n";

    /** Closing brace and newline fragment shared across test sources. */
    private static final String CLOSING_BRACE = "}\n";

    /** The tsvector column name. */
    private static final String SEARCH_VECTOR = "search_vector";

    /** The column mapping naming only the column's SQL type. */
    private static final String TSVECTOR_COLUMN_DEFINITION = "columnDefinition = \"tsvector\"";

    /** The mapping member keeping the database-computed column out of inserts. */
    private static final String NOT_INSERTABLE = "insertable = false";

    /** The mapping member keeping the database-computed column out of updates. */
    private static final String NOT_UPDATABLE = "updatable = false";

    /**
     * The generation-expression keyword — used to assert the entity does NOT carry it: the
     * expression belongs to the migration, and Hibernate validates a column by its declared type
     * cut at the first parenthesis, so a mapping carrying it never matches the database.
     */
    private static final String GENERATED_ALWAYS = "GENERATED ALWAYS AS";

    /** The GIN index hint — used to assert the generator does NOT emit a JPA index annotation. */
    private static final String USING_GIN = "USING GIN";

    /** The expected read-only getter signature. */
    private static final String GET_SEARCH_VECTOR = "public String getSearchVector()";

    @Test
    @DisplayName("Should emit @Index on @Table from @Schema(indexes = ...)")
    void shouldEmitIndexOnTable(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "@Schema(indexes = @Index(name = \"idx_company_name\", columns = {\"name\"}))\n"
            + "public interface IndexedCompany extends Identifiable<UUID> {\n"
            + "    @Nullable String getName();\n"
            + CLOSING_BRACE;

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "IndexedCompany" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "IndexedCompanyEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("@Index");
        assertThat(content).contains("idx_company_name");
        assertThat(content).contains("columnList = \"name\"");
    }

    @Test
    @DisplayName("Should emit @UniqueConstraint on @Table from @Schema(uniqueConstraints = ...)")
    void shouldEmitUniqueConstraintOnTable(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "@Schema(uniqueConstraints = @UniqueConstraint(name = \"uk_email\", columns = {\"email\"}))\n"
            + "public interface UniqueCompany extends Identifiable<UUID> {\n"
            + "    @Nullable String getEmail();\n"
            + CLOSING_BRACE;

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "UniqueCompany" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "UniqueCompanyEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("@UniqueConstraint");
        assertThat(content).contains("uk_email");
    }

    @Test
    @DisplayName("Should emit composite index")
    void shouldEmitCompositeIndex(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "@Schema(indexes = @Index(columns = {\"tenantId\", \"status\"}))\n"
            + "public interface CompositeIdx extends Identifiable<UUID> {\n"
            + "    @Nullable String getTenantId();\n"
            + CLOSING_BRACE;

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "CompositeIdx" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "CompositeIdxEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("columnList = \"tenantId, status\"");
    }

    @Test
    @DisplayName("Should map read-only tsvector column from @Schema(searchable = ...) without an @Index annotation")
    void shouldMapSearchVectorColumnFromSchemaSearchable(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "@Schema(searchable = {\"title\", \"body\"})\n"
            + "public interface SearchableArticle extends Identifiable<UUID> {\n"
            + GET_TITLE_FRAGMENT
            + "    @Nullable String getBody();\n"
            + CLOSING_BRACE;

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "SearchableArticle" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert — the GIN index is created at runtime by the
        // FullTextSearchAdditionalMappingContributor so the generator
        // must NOT emit @Index(options = "USING GIN") (invalid DDL).
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "SearchableArticleEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertReadOnlySearchVectorMapping(content);
        assertThat(content).doesNotContain(".searchVector(");
    }

    @Test
    @DisplayName("Should map read-only tsvector column from field-level @Searchable")
    void shouldMapSearchVectorColumnFromFieldLevelSearchable(@TempDir final Path tempDir) throws IOException {

        // Arrange — string-safe alternative: no @Schema, only field-level @Searchable
        final String source = SOURCE_HEADER
            + "public record TaggedArticle(@Nullable UUID id, @Searchable String title, @Searchable String body) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "TaggedArticle" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "TaggedArticleEntity" + JAVA_EXT);
        assertThat(generated).exists();
        assertReadOnlySearchVectorMapping(Files.readString(generated));
    }

    @Test
    @DisplayName("Should map read-only tsvector column when @Schema(searchable) and field-level @Searchable combine")
    void shouldMapSearchVectorColumnWhenTypeLevelAndFieldLevelSearchableCombine(@TempDir final Path tempDir)
        throws IOException {

        // Arrange — type-level lists title; field-level marks body
        final String source = SOURCE_HEADER
            + "@Schema(searchable = {\"title\"})\n"
            + "public record MixedArticle(@Nullable UUID id, String title, @Searchable String body) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "MixedArticle" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert — the merged field list shapes only the generation expression, which the
        // migration carries; the entity mapping is identical for every declaration style.
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "MixedArticleEntity" + JAVA_EXT);
        assertThat(generated).exists();
        assertReadOnlySearchVectorMapping(Files.readString(generated));
    }

    private static void assertReadOnlySearchVectorMapping(final String content) {

        assertThat(content)
            .contains(SEARCH_VECTOR, TSVECTOR_COLUMN_DEFINITION, NOT_INSERTABLE, NOT_UPDATABLE, GET_SEARCH_VECTOR)
            .doesNotContain(GENERATED_ALWAYS, USING_GIN);
    }
}
