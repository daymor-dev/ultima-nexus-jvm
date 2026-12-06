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
 * Integration tests for {@code @Id} annotation processing
 * verifying that the correct generation strategy annotations
 * are emitted on the generated entity class.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IdStrategyIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** The @GenerateEntity annotation line. */
    private static final String GENERATE_ENTITY = "@GenerateEntity\n";

    @Test
    @DisplayName("Should default to UUIDv7 for UUID id fields")
    void shouldDefaultToUuidV7ForUuidFields(@TempDir final Path tempDir) throws IOException {

        // Arrange & Act
        final String content = compileAndRead(tempDir, "UuidCompany",
            GENERATE_ENTITY + "public interface UuidCompany extends Identifiable<UUID> {\n", false);

        // Assert
        assertThat(content).contains("@UuidGenerator");
        assertThat(content).contains("VERSION_7");
    }

    @Test
    @DisplayName("Should emit SEQUENCE strategy when @Id specifies it")
    void shouldEmitSequenceStrategyWhenAnnotated(@TempDir final Path tempDir) throws IOException {

        // Arrange & Act
        final String content = compileAndRead(tempDir, "SeqCompany",
            GENERATE_ENTITY
                + "@Id(strategy = \"SEQUENCE\", sequence = \"company_seq\", allocationSize = 25)\n"
                + "public interface SeqCompany extends Identifiable<Long> {\n",
            true);

        // Assert
        assertThat(content).contains("GenerationType.SEQUENCE");
        assertThat(content).contains("@SequenceGenerator");
        assertThat(content).contains("company_seq");
        assertThat(content).contains("allocationSize = 25");
    }

    @Test
    @DisplayName("Should override column name when specified")
    void shouldOverrideColumnNameWhenSpecified(@TempDir final Path tempDir) throws IOException {

        // Arrange & Act
        final String content = compileAndRead(tempDir, "ColCompany",
            GENERATE_ENTITY
                + "@Id(columnName = \"company_id\")\n"
                + "public interface ColCompany extends Identifiable<UUID> {\n",
            true);

        // Assert
        assertThat(content).contains("name = \"company_id\"");
    }

    private static String compileAndRead(
        final Path tempDir, final String className, final String classDecl, final boolean importId)
        throws IOException {

        final String idImport;

        if (importId) {

            idImport = "import dev.daymor.ultimanexus.jvm.annotation.Id;\n";
        } else {

            idImport = "";
        }

        final String source = "package test.model;\n\nimport java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n"
            + idImport
            + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n"
            + classDecl
            + "\n    @Nullable\n    String getName();\n}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + className + JAVA_EXT, source);

        COMPILATION.compile(paths, sourceFile);

        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + className + "Entity" + JAVA_EXT);
        assertThat(generated).exists();
        return Files.readString(generated);
    }
}
