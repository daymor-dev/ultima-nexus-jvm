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
 * Integration tests for auto-detection of JSON columns on record
 * components typed as {@code Map<String, ?>} or
 * {@code com.fasterxml.jackson.databind.JsonNode}, and for
 * explicit opt-in via {@code @JsonColumn}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JsonColumnIT {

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
        + "import java.util.Map;\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.JsonColumn;\n";

    /** Expected @JdbcTypeCode marker. */
    private static final String JDBC_TYPE_CODE_MARKER = "@JdbcTypeCode(SqlTypes.JSON)";

    /** Source class name used across tests. */
    private static final String PROFILE = "Profile";

    /** Expected generated entity class name. */
    private static final String PROFILE_ENTITY = "ProfileEntity";

    /** Record source used by multiple tests (auto-detected Map). */
    private static final String PROFILE_WITH_MAP_ATTRS
        = "public record Profile(@Nullable UUID id, Map<String, Object> attributes) {}\n";

    @Test
    @DisplayName("Should emit @JdbcTypeCode(SqlTypes.JSON) for Map<String, Object> (auto-detected)")
    void shouldEmitForAutoDetectedMap(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PREFIX + GEN_ENTITY + PROFILE_WITH_MAP_ATTRS;

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + PROFILE + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + PROFILE_ENTITY + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains(JDBC_TYPE_CODE_MARKER);
        assertThat(content).contains("import org.hibernate.annotations.JdbcTypeCode;");
        assertThat(content).contains("import org.hibernate.type.SqlTypes;");
    }

    @Test
    @DisplayName("Should emit @JdbcTypeCode(SqlTypes.JSON) for explicit @JsonColumn")
    void shouldEmitForExplicitJsonColumn(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PREFIX
            + GEN_ENTITY
            + "public record Profile(@Nullable UUID id, String username, "
            + "@JsonColumn Map<String, String> preferences) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + PROFILE + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + PROFILE_ENTITY + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains(JDBC_TYPE_CODE_MARKER);
    }

    @Test
    @DisplayName("Should emit @Column(nullable = false) on non-nullable JSON field")
    void shouldEmitNullableFalseForNonNullableJsonField(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PREFIX + GEN_ENTITY + PROFILE_WITH_MAP_ATTRS;

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + PROFILE + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + PROFILE_ENTITY + JAVA_EXT);
        final String content = Files.readString(generated);
        assertThat(content).contains(JDBC_TYPE_CODE_MARKER);
        // attributes field carries @Column(nullable = false) since the record component is non-null
        assertThat(content).contains("nullable = false");
    }

    @Test
    @DisplayName("Should not emit @JdbcTypeCode for plain scalar fields")
    void shouldNotEmitForPlainScalar(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source
            = SOURCE_PREFIX + GEN_ENTITY + "public record Profile(@Nullable UUID id, String username) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + PROFILE + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + PROFILE_ENTITY + JAVA_EXT);
        final String content = Files.readString(generated);
        assertThat(content).doesNotContain(JDBC_TYPE_CODE_MARKER);
    }
}
