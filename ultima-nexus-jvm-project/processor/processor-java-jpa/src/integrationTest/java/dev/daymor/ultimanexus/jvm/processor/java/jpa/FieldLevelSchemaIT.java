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
 * Integration tests for field-level {@code @Indexed},
 * {@code @Unique}, {@code @Check} annotations and column-name
 * validation of {@code @Schema(indexes = ...)}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FieldLevelSchemaIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** The @GenerateEntity marker line. */
    private static final String GEN_ENTITY = "@GenerateEntity\n";

    /** Common source-file prefix (package + core imports). */
    private static final String SOURCE_PREFIX = "package test.model;\n\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n";

    /** Field-level annotation imports plus @GenerateEntity. */
    private static final String SOURCE_HEADER = SOURCE_PREFIX
        + "import dev.daymor.ultimanexus.jvm.annotation.Indexed;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Unique;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Check;\n\n"
        + GEN_ENTITY;

    @Test
    @DisplayName("Should emit @Index for @Indexed on a record component")
    void shouldEmitIndexForIndexedField(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER + "public record IndexedUser(@Nullable UUID id, @Indexed String name) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "IndexedUser" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "IndexedUserEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("@Index");
        assertThat(content).contains("columnList = \"name\"");
    }

    @Test
    @DisplayName("Should emit composite @Index for grouped @Indexed fields")
    void shouldEmitCompositeIndexForGroupedFields(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "public record GroupedIdx(\n"
            + "    @Nullable UUID id,\n"
            + "    @Indexed(group = \"idx_ts\") String tenantId,\n"
            + "    @Indexed(group = \"idx_ts\") String status) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "GroupedIdx" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "GroupedIdxEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("columnList = \"tenantId, status\"");
    }

    @Test
    @DisplayName("Should emit @UniqueConstraint for @Unique on a record component")
    void shouldEmitUniqueForUniqueField(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER + "public record UniqueUser(@Nullable UUID id, @Unique String email) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "UniqueUser" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "UniqueUserEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("@UniqueConstraint");
    }

    @Test
    @DisplayName("Should emit @CheckConstraint on @Column for @Check on a record component")
    void shouldEmitColumnCheckForCheckField(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "public record CheckedPost(@Nullable UUID id, @Check(\"length(title) > 3\") String title) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "CheckedPost" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "CheckedPostEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("@CheckConstraint");
        assertThat(content).contains("length(title) > 3");
    }

    @Test
    @DisplayName("Should emit table-level @CheckConstraint for type-level @Check")
    void shouldEmitTableCheckForTypeCheck(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "@Check(name = \"chk_range\", expression = \"start < end\")\n"
            + "public record DateRange(@Nullable UUID id, String start, String end) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "DateRange" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "DateRangeEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("chk_range");
        assertThat(content).contains("start < end");
    }

    @Test
    @DisplayName("Should fail compile when @Schema references unknown column")
    void shouldFailOnUnknownColumn(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PREFIX
            + "import dev.daymor.ultimanexus.jvm.annotation.Schema;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Index;\n\n"
            + GEN_ENTITY
            + "@Schema(indexes = @Index(columns = {\"nonExistent\"}))\n"
            + "public record BadSchema(@Nullable UUID id, String name) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "BadSchema" + JAVA_EXT, source);

        // Act
        final boolean success = COMPILATION.compile(paths, sourceFile).succeeded();

        // Assert — processor should reject the unknown column
        assertThat(success).isFalse();
    }
}
