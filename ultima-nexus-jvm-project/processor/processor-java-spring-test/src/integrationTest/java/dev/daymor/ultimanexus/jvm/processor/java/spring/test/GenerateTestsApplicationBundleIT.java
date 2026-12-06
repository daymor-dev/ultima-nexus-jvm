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
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving the test-suite generator runs for an entity whose
 * only annotation is a bundle the application declares in its own package.
 *
 * <p>
 * The bundle carries {@code @GenerateTests} itself, so no framework
 * annotation is written on the entity: the generator is invoked, finds the
 * entity and reads its test configuration entirely through the bundle.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsApplicationBundleIT {

    /** The package line both sources open with. */
    private static final String PACKAGE_LINE = "package test.model;\n\n";

    /** An application bundle carrying the stack, its DTO topology and the test suites. */
    private static final String TEAM_CRUD_SOURCE = PACKAGE_LINE
        + "import java.lang.annotation.Retention;\n"
        + "import java.lang.annotation.RetentionPolicy;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.CrudApi;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n\n"
        + "@CrudApi\n"
        + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
        + "@GenerateTests\n"
        + "@Retention(RetentionPolicy.CLASS)\n"
        + "public @interface TeamCrud {}\n";

    /** An entity carrying nothing but the application bundle. */
    private static final String WIDGET_SOURCE = PACKAGE_LINE
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n\n"
        + "@TeamCrud\n"
        + "public record Widget(@Nullable UUID id, String name) {}\n";

    @Test
    @DisplayName("Should generate the test suites for an entity declaring them through an application bundle")
    void shouldGenerateSuitesWhenApplicationBundleCarriesThem(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource("test/model/TeamCrud.java", TEAM_CRUD_SOURCE);

        // Act
        GenerateTestsProcessorBundleIT.GENERATE_TESTS.compile(paths,
            GenerateTestsProcessorBundleIT.writeEntity(paths, WIDGET_SOURCE));

        // Assert
        assertThat(GenerateTestsProcessorBundleIT.generated(paths, GenerateTestsProcessorBundleIT.FT_SUFFIX)).exists();
    }
}
