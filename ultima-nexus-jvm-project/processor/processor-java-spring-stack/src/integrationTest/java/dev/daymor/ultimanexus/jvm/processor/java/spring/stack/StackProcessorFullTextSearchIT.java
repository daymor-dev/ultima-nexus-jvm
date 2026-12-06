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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the full-text search column the {@link StackProcessor}
 * writes into the compilation's migration.
 *
 * <p>
 * The generated entity maps the {@code search_vector} column by its type alone,
 * so the migration is the only place the {@code tsvector} generation expression
 * exists — and therefore the only place the fields declared through
 * {@code @Schema(searchable = ...)} and through field-level {@code @Searchable}
 * can be seen merged.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorFullTextSearchIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Where the generated Flyway scripts are written under the class output. */
    private static final String MIGRATION_DIR = "META-INF/db/migration";

    /** The package, imports, and stack annotation every fixture shares. */
    private static final String SOURCE_HEADER = "package test.model;\n\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Schema;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Searchable;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n"
        + "@GenerateStack\n";

    /** The identity declaration, identity ordering, and closing brace every fixture record ends with. */
    private static final String IDENTITY = "    implements Identifiable<UUID> {\n\n"
        + "    @Override\n"
        + "    public int compareTo(final Identifiable<UUID> other) {\n        return 0;\n    }\n}\n";

    /** The generated-column keyword the migration declares the search vector with. */
    private static final String TSVECTOR_GENERATED = "tsvector GENERATED ALWAYS AS";

    /** The expected coalesce(title, '') fragment. */
    private static final String COALESCE_TITLE = "coalesce(title, '')";

    /** The expected coalesce(body, '') fragment. */
    private static final String COALESCE_BODY = "coalesce(body, '')";

    /** Both fields in one vector, in declaration order. */
    private static final String TITLE_THEN_BODY = COALESCE_TITLE + " || ' ' || " + COALESCE_BODY;

    @Test
    @DisplayName("Should merge @Schema(searchable) with field-level @Searchable in the migration's tsvector column")
    void shouldMergeTypeLevelAndFieldLevelSearchableWhenWritingMigration(@TempDir final Path tempDir)
        throws IOException {

        // Arrange — type-level lists title; field-level marks body
        final String source = SOURCE_HEADER
            + "@Schema(searchable = {\"title\"})\n"
            + "public record MixedArticle(\n"
            + "    @Nullable UUID id, @Nullable String title, @Searchable @Nullable String body)\n"
            + IDENTITY;

        // Act
        final String script = generateMigration(tempDir, "MixedArticle", source, "mixed_article");

        // Assert
        assertThat(script).contains(TSVECTOR_GENERATED, COALESCE_TITLE, COALESCE_BODY, TITLE_THEN_BODY);
    }

    @Test
    @DisplayName("Should write the tsvector column from field-level @Searchable into the migration")
    void shouldWriteSearchVectorColumnWhenOnlyFieldLevelSearchableDeclared(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "public record TaggedArticle(\n"
            + "    @Nullable UUID id, @Searchable @Nullable String title, @Searchable @Nullable String body)\n"
            + IDENTITY;

        // Act
        final String script = generateMigration(tempDir, "TaggedArticle", source, "tagged_article");

        // Assert
        assertThat(script).contains(TSVECTOR_GENERATED, COALESCE_TITLE, COALESCE_BODY, TITLE_THEN_BODY);
    }

    private static
        String generateMigration(final Path tempDir, final String typeName, final String source, final String tableName)
            throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, paths.writeSource(PACKAGE_PATH + "/" + typeName + JAVA_EXT, source));

        return Files.readString(createScript(paths.output(MIGRATION_DIR), tableName));
    }

    private static Path createScript(final Path migrationDir, final String tableName) throws IOException {

        final String suffix = "__create_" + tableName + ".sql";

        try (Stream<Path> scripts = Files.list(migrationDir)) {

            return scripts.filter(script -> script.toString().endsWith(suffix))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No migration script ending with " + suffix));
        }
    }
}
