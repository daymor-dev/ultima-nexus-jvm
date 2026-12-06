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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving the test-suite generator resolves its CRUD
 * surface through a bundling annotation, not only through a directly
 * written {@code @GenerateStack}.
 *
 * <p>
 * A bundle such as {@code @CrudApi} carries the generation trigger so
 * one annotation declares a whole stack. The suites generated for such
 * an entity must match the suites generated for the equivalent entity
 * that spells the trigger out, so both shapes are compiled here and
 * their output compared.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsProcessorBundleIT {

    /** Suffix of the generated functional-test suite. */
    static final String FT_SUFFIX = "FT";

    /** Suffix of the generated repository integration-test suite. */
    static final String REPOSITORY_IT_SUFFIX = "RepositoryIT";

    /** The import of the test-profile annotation a bundled entity declares. */
    static final String PROFILE_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.TestProfile;\n";

    /** Compiles sources with the test-suite generator alone. */
    static final ProcessorCompilation GENERATE_TESTS = ProcessorCompilation.of(GenerateTestsProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The entity name used by every compiled sample. */
    private static final String TEST_CLASS = "Widget";

    /**
     * The stack processor, named rather than referenced: it lives in a
     * module this one does not depend on, and the real build always runs
     * both processors in one compilation.
     */
    private static final String STACK_PROCESSOR
        = "dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackProcessor";

    /** Compiles sources with the stack processor and the test-suite generator together. */
    private static final ProcessorCompilation WITH_STACK
        = ProcessorCompilation.named(STACK_PROCESSOR, GenerateTestsProcessor.class.getName());

    /** The compiler error raised when a generator emits the same file twice. */
    private static final String RECREATE_ERROR = "Attempt to recreate a file";

    /** The trigger written directly on an entity. */
    private static final String STACK_TRIGGER = "@GenerateStack\n";

    /** The import of the directly written trigger. */
    private static final String STACK_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n";

    /** The bundling annotation carrying the trigger. */
    private static final String BUNDLE_TRIGGER = "@CrudApi\n";

    /** The import of the bundling annotation. */
    private static final String BUNDLE_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.CrudApi;\n";

    @Test
    @DisplayName("Should generate test suites for an entity declaring its stack directly")
    void shouldGenerateSuitesWhenStackDeclaredDirectly(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        GENERATE_TESTS.compile(paths, writeEntity(paths, directStackSource()));

        // Assert
        assertThat(generated(paths, FT_SUFFIX)).exists();
        assertThat(generated(paths, REPOSITORY_IT_SUFFIX)).exists();
    }

    @Test
    @DisplayName("Should generate test suites for an entity declaring its stack through a bundle")
    void shouldGenerateSuitesWhenStackDeclaredThroughBundle(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        GENERATE_TESTS.compile(paths, writeEntity(paths, bundledStackSource()));

        // Assert
        assertThat(generated(paths, FT_SUFFIX)).exists();
        assertThat(generated(paths, REPOSITORY_IT_SUFFIX)).exists();
    }

    @Test
    @DisplayName("Should generate the same suites whether the stack is bundled or direct")
    void shouldGenerateSameSuitesForBundledAndDirectStack(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths direct = CompilationPaths.under(tempDir.resolve("direct"));
        final CompilationPaths bundled = CompilationPaths.under(tempDir.resolve("bundled"));

        // Act
        GENERATE_TESTS.compile(direct, writeEntity(direct, directStackSource()));
        GENERATE_TESTS.compile(bundled, writeEntity(bundled, bundledStackSource()));

        // Assert
        assertThat(generatedNames(bundled)).isEqualTo(generatedNames(direct));
    }

    @Test
    @DisplayName("Should generate test suites for a bundled entity declaring a test profile")
    void shouldGenerateSuitesWhenBundledStackDeclaresProfile(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        GENERATE_TESTS.compile(paths, writeEntity(paths, bundledStackWithProfileSource()));

        // Assert
        assertThat(generated(paths, FT_SUFFIX)).exists();
        assertThat(generated(paths, REPOSITORY_IT_SUFFIX)).exists();
    }

    @Test
    @DisplayName("Should generate test suites while the stack processor runs in the same compilation")
    void shouldGenerateSuitesAlongsideStackProcessor(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        WITH_STACK.compile(paths, writeEntity(paths, directStackSource()));

        // Assert
        assertThat(generated(paths, FT_SUFFIX)).exists();
        assertThat(generated(paths, REPOSITORY_IT_SUFFIX)).exists();
    }

    @Test
    @DisplayName("Should generate bundled test suites while the stack processor runs in the same compilation")
    void shouldGenerateBundledSuitesAlongsideStackProcessor(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        WITH_STACK.compile(paths, writeEntity(paths, bundledStackWithProfileSource()));

        // Assert
        assertThat(generated(paths, FT_SUFFIX)).exists();
        assertThat(generated(paths, REPOSITORY_IT_SUFFIX)).exists();
    }

    @Test
    @DisplayName("Should generate each stack file once when both processors run over a bundled entity")
    void shouldGenerateEachFileOnceWhenBothProcessorsRun(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        final List<String> errors
            = WITH_STACK.compile(paths, writeEntity(paths, bundledStackWithProfileSource())).errors();

        // Assert — a processor re-offered its own annotations would emit every file twice
        assertThat(errors).noneMatch(error -> error.contains(RECREATE_ERROR));
    }

    private static String directStackSource() {

        return entitySource(STACK_TRIGGER, STACK_IMPORT, "");
    }

    static String bundledStackWithProfileSource() {

        return entitySource(BUNDLE_TRIGGER, BUNDLE_IMPORT, PROFILE_IMPORT);
    }

    private static String bundledStackSource() {

        return entitySource(BUNDLE_TRIGGER, BUNDLE_IMPORT, "");
    }

    static String entitySource(final String trigger, final String triggerImport, final String profileImport) {

        final String generateTests;

        if (profileImport.isEmpty()) {

            generateTests = "@GenerateTests\n";
        } else {

            generateTests = "@GenerateTests(profile = @TestProfile(activeProfiles = \"test\"))\n";
        }
        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + triggerImport
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n"
            + profileImport
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + trigger
            + generateTests
            + "public record "
            + TEST_CLASS
            + "(@Nullable UUID id, String name) {}\n";
    }

    static Path generated(final CompilationPaths paths, final String suffix) {

        return paths.generated(PACKAGE_PATH + "/" + TEST_CLASS + suffix + JAVA_EXT);
    }

    private static List<String> generatedNames(final CompilationPaths paths) throws IOException {

        try (Stream<Path> files = Files.walk(paths.generatedDir())) {

            return files.filter(Files::isRegularFile)
                .map(Path::getFileName)
                .filter(Objects::nonNull)
                .map(Path::toString)
                .sorted()
                .toList();
        }
    }

    static Path writeEntity(final CompilationPaths paths, final String source) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, source);
    }
}
