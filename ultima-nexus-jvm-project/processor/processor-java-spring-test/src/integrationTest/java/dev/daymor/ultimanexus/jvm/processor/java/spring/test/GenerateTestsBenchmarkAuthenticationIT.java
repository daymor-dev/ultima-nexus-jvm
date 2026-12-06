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
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving a generated benchmark authenticates the way the generated functional suite does.
 *
 * <p>
 * The framework's filter chain answers {@code 401} to every request without a credential once one entity is
 * {@code @Secured}, owned, or the tenant is read from the token, so a benchmark that sent none could measure nothing.
 * Each test compiles entities through the stack and the test processor, with the application the benchmarks boot, and
 * reads the generated benchmark source.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsBenchmarkAuthenticationIT {

    /** The package the fixtures are declared in. */
    private static final String PACKAGE_PATH = "test/model";

    /** The extension of a Java source. */
    private static final String JAVA = ".java";

    /** The stack processor, named: it lives in a module this one does not depend on. */
    private static final String STACK_PROCESSOR
        = "dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackProcessor";

    /** The stack and every benchmark an entity carries, over the blocking controller. */
    private static final String BENCHMARKED = "@GenerateStack\n@GenerateTests(performance = true)\n@ExposeRest\n";

    /** The configuration registering the decoder of the benchmark tokens. */
    private static final String DECODER_CONFIGURATION = "SecuredFtTestConfig.class";

    /** The header carrying the benchmark token. */
    private static final String AUTHORIZATION = "\"Authorization\"";

    /** An entity of an application that secures nothing. */
    private static final String NOTE = "Note";

    /** A secured entity. */
    private static final String VAULT = "Vault";

    /** A tenant-scoped entity. */
    private static final String TICKET = "Ticket";

    /** The row-level tenant scope. */
    private static final String TENANT_SCOPED = "@TenantScoped\n";

    /** The suffix of an entity's benchmark. */
    private static final String SUFFIX = "PT";

    @Test
    @DisplayName("A benchmark of an application that secures nothing sends no credential")
    void shouldSendNoCredentialWhenNothingIsSecured(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = new ArrayList<>(application(paths));
        sources.add(entity(paths, NOTE, BENCHMARKED));

        // Act
        compiler().compile(paths, sources);

        // Assert
        assertThat(benchmark(paths, NOTE)).doesNotContain(DECODER_CONFIGURATION).doesNotContain(AUTHORIZATION);
    }

    @Test
    @DisplayName("The benchmarks of every entity of an application with a secured entity authenticate")
    void shouldAuthenticateEveryBenchmarkWhenOneEntityIsSecured(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = new ArrayList<>(application(paths));
        sources.add(entity(paths, NOTE, BENCHMARKED));
        sources.add(entity(paths, VAULT, BENCHMARKED + "@Secured(readRoles = \"USER\")\n"));

        // Act
        compiler().compile(paths, sources);

        // Assert
        for (final String entity: List.of(NOTE, VAULT)) {

            assertThat(benchmark(paths, entity)).as(entity + SUFFIX)
                .contains(DECODER_CONFIGURATION)
                .contains("getExtraConfigurations()")
                .contains("Bearer ")
                .contains("benchmarkTokens().mintForRoles(\"USER\")");
        }
    }

    @Test
    @DisplayName("A benchmark of a tenant-scoped entity names its tenant in the header and sends no token")
    void shouldNameTenantInHeaderWhenTenantIsResolvedFromHeader(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = new ArrayList<>(application(paths));
        sources.add(entity(paths, TICKET, BENCHMARKED + TENANT_SCOPED));

        // Act
        compiler().compile(paths, sources);

        // Assert
        assertThat(benchmark(paths, TICKET)).contains("ultima-nexus.tenancy.header-name")
            .doesNotContain(DECODER_CONFIGURATION)
            .doesNotContain(AUTHORIZATION);
    }

    @Test
    @DisplayName("A benchmark of an application reading the tenant from the token signs the tenant into its token")
    void shouldSignTenantIntoTokenWhenTenantIsResolvedFromToken(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = new ArrayList<>(application(paths));
        sources.add(entity(paths, TICKET, BENCHMARKED + TENANT_SCOPED));

        // Act
        compiler().withOption("ultimanexus.tenancy.resolver", "CLAIM").compile(paths, sources);

        // Assert
        assertThat(benchmark(paths, TICKET)).contains(DECODER_CONFIGURATION)
            .contains(
                "benchmarkTokens().mintWithClaims(Map.of(environment.getProperty(\"ultima-nexus.tenancy.claim-name\"")
            .doesNotContain("header-name");
    }

    private static String benchmark(final CompilationPaths paths, final String entity) throws IOException {

        return Files.readString(paths.generated(PACKAGE_PATH + "/" + entity + SUFFIX + JAVA));
    }

    private static ProcessorCompilation compiler() {

        return ProcessorCompilation.named(STACK_PROCESSOR, GenerateTestsProcessor.class.getName());
    }

    private static List<Path> application(final CompilationPaths paths) throws IOException {

        return List.of(
            paths.writeSource(PACKAGE_PATH + "/Nullable" + JAVA,
                "package test.model;\n\nimport java.lang.annotation.ElementType;\n"
                    + "import java.lang.annotation.Target;\n\n@Target(ElementType.TYPE_USE)\n"
                    + "public @interface Nullable {}\n"),
            paths.writeSource(PACKAGE_PATH + "/ShopApplication" + JAVA,
                "package test.model;\n\nimport dev.daymor.ultimanexus.jvm.annotation.GenerateApplication;\n"
                    + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n\n@GenerateApplication\n"
                    + "@GenerateTests\npublic final class ShopApplication {\n\n    private ShopApplication() {}\n}\n"));
    }

    private static Path entity(final CompilationPaths paths, final String name, final String annotations)
        throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + name + JAVA,
            "package test.model;\n\nimport java.util.UUID;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.Secured;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;\n\n"
                + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
                + annotations
                + "public record "
                + name
                + "(@Nullable UUID id, String label) {}\n");
    }
}
