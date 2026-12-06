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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests verifying that the entity processor emits
 * Hibernate-proxy-aware code once this module's extension is on the
 * processor path, with the real Java compiler.
 *
 * <p>
 * The module registers no processor of its own: the one entity
 * processor picks the Hibernate contributions up through the extension
 * registry, so each {@code @GenerateEntity} type has exactly one owner.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HibernateEntityGenerationIT {

    /** Hibernate proxy class name expected in generated code. */
    private static final String HIBERNATE_PROXY = "HibernateProxy";

    /** Generated entity suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Test class name. */
    private static final String TEST_CLASS = "/TestCompany";

    /** Compiles sources with the entity processor in processor-only mode. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    @Test
    @DisplayName("Should generate entity with HibernateProxy" + " in equals")
    void shouldGenerateEntityWithHibernateProxyInEquals(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generated(PACKAGE_PATH + TEST_CLASS + ENTITY_SUFFIX + JAVA_EXT);
        final String content = Files.readString(generated);
        assertThat(content).contains(HIBERNATE_PROXY)
            .contains("class TestCompanyEntity")
            .contains("implements TestCompany");
    }

    @Test
    @DisplayName("Should generate proxy-aware hashCode")
    void shouldGenerateProxyAwareHashCode(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generated(PACKAGE_PATH + TEST_CLASS + ENTITY_SUFFIX + JAVA_EXT);
        final String content = Files.readString(generated);
        assertThat(content).contains("hashCode()").contains(HIBERNATE_PROXY);
    }

    /**
     * Writes a minimal {@code TestCompany} source file annotated
     * with {@code @GenerateEntity} into the source directory.
     *
     * @param  paths       the compilation directories
     * @return             the path to the written source file
     * @throws IOException if writing the file fails
     */
    private static Path writeTestSource(final CompilationPaths paths) throws IOException {

        return paths.writeSource(PACKAGE_PATH + TEST_CLASS + JAVA_EXT,
            "package test.model;\n"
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
                + "}\n");
    }
}
