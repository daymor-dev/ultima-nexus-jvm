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
 * Integration tests proving the test-suite generator reads the security an
 * entity declares through a bundle that itself carries a bundle.
 *
 * <p>
 * {@code @SecuredCrudApi} carries {@code @CrudApi} — which carries the stack
 * trigger — together with {@code @Secured} and {@code @Observed}. Every one of
 * them is read from the annotation classes on the classpath, so a carried
 * annotation erased from a class file would drop the secured access suite
 * without any compile error.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsSecuredBundleIT {

    /** The bundling annotation carrying another bundle plus the security and observability triggers. */
    private static final String SECURED_BUNDLE_TRIGGER = "@SecuredCrudApi\n";

    /** The import of the nested bundling annotation. */
    private static final String SECURED_BUNDLE_IMPORT
        = "import dev.daymor.ultimanexus.jvm.annotation.SecuredCrudApi;\n";

    /** The functional-test mixin proving the secured access matrix. */
    private static final String SECURED_ACCESS_MIXIN = "FTSecuredAccessTest";

    @Test
    @DisplayName("Should generate the secured access suite for an entity declaring a nested secured bundle")
    void shouldGenerateSecuredSuiteWhenStackDeclaredThroughNestedBundle(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        GenerateTestsProcessorBundleIT.GENERATE_TESTS.compile(paths,
            GenerateTestsProcessorBundleIT.writeEntity(paths, securedBundleSource()));

        // Assert
        assertThat(GenerateTestsProcessorBundleIT.generated(paths, GenerateTestsProcessorBundleIT.FT_SUFFIX)).content()
            .contains(SECURED_ACCESS_MIXIN)
            .contains("FTBearerWriteTest");
        assertThat(GenerateTestsProcessorBundleIT.generated(paths, GenerateTestsProcessorBundleIT.REPOSITORY_IT_SUFFIX))
            .exists();
    }

    @Test
    @DisplayName("Should not generate the secured access suite for an entity declaring the unsecured bundle")
    void shouldNotGenerateSecuredSuiteWhenStackDeclaredThroughUnsecuredBundle(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        GenerateTestsProcessorBundleIT.GENERATE_TESTS.compile(paths, GenerateTestsProcessorBundleIT.writeEntity(paths,
            GenerateTestsProcessorBundleIT.bundledStackWithProfileSource()));

        // Assert
        assertThat(GenerateTestsProcessorBundleIT.generated(paths, GenerateTestsProcessorBundleIT.FT_SUFFIX)).content()
            .doesNotContain(SECURED_ACCESS_MIXIN);
    }

    private static String securedBundleSource() {

        return GenerateTestsProcessorBundleIT.entitySource(SECURED_BUNDLE_TRIGGER, SECURED_BUNDLE_IMPORT,
            GenerateTestsProcessorBundleIT.PROFILE_IMPORT);
    }
}
