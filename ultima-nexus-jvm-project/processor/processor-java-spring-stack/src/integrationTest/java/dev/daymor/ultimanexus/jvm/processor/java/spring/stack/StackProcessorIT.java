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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} verifying end-to-end
 * annotation processing with the real Java compiler. Ensures that
 * {@code @GenerateStack} produces the complete CRUD stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Test class name. */
    private static final String TEST_CLASS = "TestCompany";

    /** Generated entity suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Repository layer suffix. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Controller layer suffix. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** Table name written through the nested-annotation probe. */
    private static final String NESTED_TABLE_NAME = "nested_company";

    /** Seconds the nested-annotation probe may take before it is treated as looping. */
    private static final int NESTED_TIMEOUT_SECONDS = 120;

    /** Simple name of the entity the nested-annotation probe relates to. */
    private static final String RELATED_CLASS = "TestBranch";

    /** The import the nested-annotation probes add. */
    private static final String NESTED_CONFIG_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;\n";

    /** Opening of the nested {@code @EntityConfig} declaration. */
    private static final String NESTED_STACK_PREFIX = "@GenerateStack(entity = @EntityConfig(tableName = \"";

    /** Closing of the nested {@code @EntityConfig} declaration. */
    private static final String NESTED_STACK_SUFFIX = "\"))\n";

    @Test
    @DisplayName("Should generate full CRUD stack from @GenerateStack record")
    void shouldGenerateFullCrudStackFromRecord(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths);

        // Act
        STACK.compile(paths, sourceFile);

        // Assert — entity generated
        final Path entityFile
            = paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + ENTITY_SUFFIX + JAVA_EXT);
        assertThat(entityFile).exists();
        final String entityContent = Files.readString(entityFile);
        assertThat(entityContent).contains("class TestCompanyEntity");
        assertThat(entityContent).contains("@Entity");
    }

    @Test
    @DisplayName("Should generate repository from @GenerateStack record")
    void shouldGenerateRepositoryFromRecord(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths);

        // Act
        STACK.compile(paths, sourceFile);

        // Assert — repository generated
        final Path repoFile
            = paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + REPOSITORY_SUFFIX + JAVA_EXT);
        assertThat(repoFile).exists();
        final String repoContent = Files.readString(repoFile);
        assertThat(repoContent).contains("interface TestCompanyRepository");
        assertThat(repoContent).contains("@Repository");
    }

    @Test
    @DisplayName("Should generate controller from @GenerateStack record")
    void shouldGenerateControllerFromRecord(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths);

        // Act
        STACK.compile(paths, sourceFile);

        // Assert — controller generated
        final Path ctrlFile
            = paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + CONTROLLER_SUFFIX + JAVA_EXT);
        assertThat(ctrlFile).exists();
        final String ctrlContent = Files.readString(ctrlFile);
        assertThat(ctrlContent).contains("class TestCompanyController");
        assertThat(ctrlContent).contains("@RestController");
    }

    @Test
    @DisplayName("Should generate all six CRUD files from @GenerateStack record")
    void shouldGenerateAllSixCrudFiles(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths);

        // Act
        STACK.compile(paths, sourceFile);

        // Assert — all 6 files exist
        assertThat(paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + ENTITY_SUFFIX + JAVA_EXT)).exists();
        assertThat(paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + REPOSITORY_SUFFIX + JAVA_EXT))
            .exists();
        assertThat(paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + "OutputPort" + JAVA_EXT)).exists();
        assertThat(paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + "Service" + JAVA_EXT)).exists();
        assertThat(paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + "InputAdapter" + JAVA_EXT)).exists();
        assertThat(paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + CONTROLLER_SUFFIX + JAVA_EXT))
            .exists();
    }

    /**
     * A nested annotation is its own value in the Java model, so a reader that
     * unwraps attribute values without a fixed-point guard never terminates on
     * one. That defect hung the whole processing round rather than failing it,
     * and no other test here declares a nested annotation — this probe is what
     * keeps the generator honest about reading one.
     *
     * @param  tempDir     the compilation scratch directory
     * @throws IOException when the probe source cannot be written
     */
    @Test
    @Timeout(NESTED_TIMEOUT_SECONDS)
    @DisplayName("Should generate the stack when the entity config is a nested annotation")
    void shouldGenerateStackFromNestedEntityConfig(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, nestedConfigSource());
        paths.writeSource(PACKAGE_PATH + "/" + RELATED_CLASS + JAVA_EXT, relatedEntitySource());

        // Act
        STACK.compile(paths, sourceFile);

        // Assert
        final Path entityFile
            = paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + ENTITY_SUFFIX + JAVA_EXT);
        assertThat(entityFile).exists();
        assertThat(Files.readString(entityFile)).contains(NESTED_TABLE_NAME);
    }

    private static String nestedConfigSource() {

        return sourceWith(NESTED_CONFIG_IMPORT, NESTED_STACK_PREFIX + NESTED_TABLE_NAME + NESTED_STACK_SUFFIX,
            TEST_CLASS, "    @Nullable Set<TestBranch> branches\n");
    }

    private static String relatedEntitySource() {

        return sourceWith(NESTED_CONFIG_IMPORT, NESTED_STACK_PREFIX + "nested_branch" + NESTED_STACK_SUFFIX,
            RELATED_CLASS, "");
    }

    private static String testSource() {

        return sourceWith("", "@GenerateStack\n", TEST_CLASS, "");
    }

    /**
     * Builds a probe record, so every variant shares one preamble.
     *
     * @param  extraImport     an additional import line, or empty
     * @param  stackAnnotation the {@code @GenerateStack} line to apply
     * @param  simpleName      the record's simple name
     * @param  extraComponent  an additional trailing component line, or empty
     * @return                 the probe source
     */
    private static String sourceWith(
        final String extraImport, final String stackAnnotation, final String simpleName, final String extraComponent) {

        final String trailingComma;

        if (extraComponent.isEmpty()) {

            trailingComma = "\n";
        } else {

            trailingComma = ",\n";
        }
        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import java.util.Set;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + extraImport
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n"
            + "\n"
            + stackAnnotation
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "public record "
            + simpleName
            + "(\n"
            + "    @Nullable UUID id,\n"
            + "    @Nullable String name"
            + trailingComma
            + extraComponent
            + ") implements Identifiable<UUID> {\n"
            + "\n"
            + "    @Override\n"
            + "    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n"
            + "    }\n"
            + "}\n";
    }

    private static Path writeTestSource(final CompilationPaths paths) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, testSource());
    }
}
