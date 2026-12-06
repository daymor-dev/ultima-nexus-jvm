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
 * Integration tests for {@link JpaGenerateEntityProcessor}
 * verifying end-to-end annotation processing with the real
 * Java compiler.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaGenerateEntityProcessorIT {

    /** Generated entity suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Test class name. */
    private static final String TEST_CLASS = "/TestCompany";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    @Test
    @DisplayName("Should generate entity from interface source")
    void shouldGenerateEntityFromInterfaceSource(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + TEST_CLASS + JAVA_EXT, testSource());

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + TEST_CLASS + ENTITY_SUFFIX + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains("class TestCompanyEntity").contains("implements TestCompany").contains("@Entity");
    }

    @Test
    @DisplayName("Should generate entity with id and properties")
    void shouldGenerateEntityWithIdAndProperties(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + TEST_CLASS + JAVA_EXT, testSource());

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + TEST_CLASS + ENTITY_SUFFIX + JAVA_EXT);
        final String content = Files.readString(generated);
        assertThat(content).contains("@Id").contains("getId()").contains("getName()");
    }

    /**
     * Returns the test interface source code as a string.
     *
     * @return The source code.
     */
    private static String testSource() {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation"
            + ".GenerateEntity;\n"
            + "import dev.daymor.ultimanexus.jvm.domain"
            + ".identifiable.Identifiable;\n"
            + "\n"
            + "@GenerateEntity\n"
            + "public interface TestCompany"
            + " extends Identifiable<UUID> {\n"
            + "\n"
            + "    @Nullable\n"
            + "    String getName();\n"
            + "}\n";
    }
}
