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
 * Integration tests for {@code @CompositeKey} annotation
 * processing, verifying that the composite key class and
 * entity with {@code @EmbeddedId} are generated correctly.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CompositeKeyIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** Common source header for composite key tests. */
    private static final String SOURCE_HEADER = "package test.model;\n\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.CompositeKey;\n"
        + "import org.jspecify.annotations.Nullable;\n\n"
        + "@GenerateEntity\n";

    /** Common source footer. */
    private static final String SOURCE_FOOTER = "    @Nullable String name) {}\n";

    /** The generated key class name. */
    private static final String KEY_CLASS_NAME = "TenantCompanyId";

    @Test
    @DisplayName("Should generate @Embeddable key class and entity with @EmbeddedId")
    void shouldGenerateCompositeKeyAndEntity(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = SOURCE_HEADER
            + "public record TenantCompany(\n"
            + "    @CompositeKey String tenantId,\n"
            + "    @CompositeKey String companyId,\n"
            + SOURCE_FOOTER;

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "TenantCompany" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert — key class
        final Path keyFile = paths.generatedDir().resolve(PACKAGE_PATH + KEY_CLASS_NAME + JAVA_EXT);
        assertThat(keyFile).exists();
        final String keyContent = Files.readString(keyFile);
        assertThat(keyContent).contains("@Embeddable");
        assertThat(keyContent).contains("implements Serializable");
        assertThat(keyContent).contains("tenant_id");
        assertThat(keyContent).contains("company_id");

        // Assert — entity class
        final Path entityFile = paths.generatedDir().resolve(PACKAGE_PATH + "TenantCompanyEntity" + JAVA_EXT);
        assertThat(entityFile).exists();
        final String entityContent = Files.readString(entityFile);
        assertThat(entityContent).contains("@EmbeddedId");
        assertThat(entityContent).contains(KEY_CLASS_NAME);
        assertThat(entityContent).doesNotContain("@GeneratedValue");
    }

    @Test
    @DisplayName("Should fail when only one field has @CompositeKey")
    void shouldFailWithSingleCompositeKey(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source
            = SOURCE_HEADER + "public record BadKey(\n" + "    @CompositeKey String onlyOne,\n" + SOURCE_FOOTER;

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "BadKey" + JAVA_EXT, source);

        // Act
        final boolean success = COMPILATION.compile(paths, sourceFile).succeeded();

        // Assert — compilation should fail
        assertThat(success).isFalse();
    }
}
