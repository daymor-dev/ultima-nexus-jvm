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
 * Integration tests for auto-detection of
 * {@code @ElementCollection} on record components typed as
 * {@code Set<T>} / {@code List<T>} / {@code Collection<T>}
 * where {@code T} is a JDK scalar or enum.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ElementCollectionIT {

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
        + "import java.util.Collection;\n"
        + "import java.util.List;\n"
        + "import java.util.Set;\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n";

    /** The expected @ElementCollection marker. */
    private static final String ELEMENT_COLLECTION_MARKER = "@ElementCollection";

    /** The expected @CollectionTable marker. */
    private static final String COLLECTION_TABLE_MARKER = "@CollectionTable";

    /** The expected @OrderColumn marker. */
    private static final String ORDER_COLUMN_MARKER = "@OrderColumn";

    /** Source class name used across tests. */
    private static final String ARTICLE = "Article";

    /** Expected generated entity class name. */
    private static final String ARTICLE_ENTITY = "ArticleEntity";

    @Test
    @DisplayName("Should emit @ElementCollection for Set<String>")
    void shouldEmitForSetOfStrings(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source
            = SOURCE_PREFIX + GEN_ENTITY + "public record Article(@Nullable UUID id, Set<String> tags) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + ARTICLE + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + ARTICLE_ENTITY + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains(ELEMENT_COLLECTION_MARKER);
        assertThat(content).contains(COLLECTION_TABLE_MARKER);
        assertThat(content).contains("name = \"article_tags\"");
        assertThat(content).contains("name = \"article_id\"");
        assertThat(content).contains("name = \"tag\"");
        assertThat(content).doesNotContain(ORDER_COLUMN_MARKER);
    }

    @Test
    @DisplayName("Should emit @OrderColumn for List<String>")
    void shouldEmitOrderColumnForListOfStrings(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source
            = SOURCE_PREFIX + GEN_ENTITY + "public record Article(@Nullable UUID id, List<String> tags) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + ARTICLE + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + ARTICLE_ENTITY + JAVA_EXT);
        final String content = Files.readString(generated);
        assertThat(content).contains(ELEMENT_COLLECTION_MARKER);
        assertThat(content).contains(ORDER_COLUMN_MARKER);
        assertThat(content).contains("name = \"tags_order\"");
    }

    @Test
    @DisplayName("Should emit @Enumerated(STRING) for Set<Enum>")
    void shouldEmitEnumeratedForSetOfEnum(@TempDir final Path tempDir) throws IOException {

        // Arrange — declare an enum in the same source and use it as collection element
        final String source = SOURCE_PREFIX
            + GEN_ENTITY
            + "public record Article(@Nullable UUID id, Set<Article.State> states) {\n"
            + "    public enum State { DRAFT, PUBLISHED, ARCHIVED }\n"
            + "}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + ARTICLE + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + ARTICLE_ENTITY + JAVA_EXT);
        final String content = Files.readString(generated);
        assertThat(content).contains(ELEMENT_COLLECTION_MARKER);
        assertThat(content).contains("@Enumerated(EnumType.STRING)");
    }

    @Test
    @DisplayName("Should not emit @ElementCollection for plain scalar field")
    void shouldNotEmitForPlainScalar(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_PREFIX + GEN_ENTITY + "public record Article(@Nullable UUID id, String name) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + ARTICLE + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + ARTICLE_ENTITY + JAVA_EXT);
        final String content = Files.readString(generated);
        assertThat(content).doesNotContain(ELEMENT_COLLECTION_MARKER);
        assertThat(content).doesNotContain(COLLECTION_TABLE_MARKER);
    }
}
