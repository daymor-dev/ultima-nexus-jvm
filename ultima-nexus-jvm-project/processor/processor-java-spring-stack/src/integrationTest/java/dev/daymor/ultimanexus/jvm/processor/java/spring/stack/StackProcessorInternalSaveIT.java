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
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} verifying {@code CrudOperation.SAVE_INTERNAL}: the generated
 * service, ports and store adapter keep their save while no transport (REST controller, typed client) exposes
 * a create, on every persistence backend, exercised through the real Java compiler.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorInternalSaveIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** The entity source path shared by every backend. */
    private static final String SOURCE_PATH = "test/model/Share.java";

    /** The generated-source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** The output-port save mixin a service keeps. */
    private static final String SAVE_CALL = "OutputPortSave";

    /** The generated controller simple-name suffix. */
    private static final String CONTROLLER = "Controller.java";

    /** The generated service file name. */
    private static final String SERVICE = "ShareService.java";

    /** The create mixin a controller implements. */
    private static final String POST_MAPPING = "ControllerSave";

    /** The imports shared by every entity source. */
    private static final String PREAMBLE = "package test.model;\n\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n";

    /** The internal-save stack declaration. */
    private static final String INTERNAL_STACK = "@GenerateStack(operations = {CrudOperation.SAVE_INTERNAL, "
        + "CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL})\n";

    /** The exposed-save stack declaration. */
    private static final String EXPOSED_STACK
        = "@GenerateStack(operations = {CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL})\n";

    /** The record body. */
    private static final String RECORD = "public record Share(@Nullable UUID id, String name) {}\n";

    @Test
    @DisplayName("Should keep the service save and generate no create route on a JPA store")
    void shouldKeepServiceSaveWithoutCreateRouteOnJpa(@TempDir final Path tempDir) throws IOException {

        generate(tempDir, INTERNAL_STACK);
    }

    @Test
    @DisplayName("Should keep the service save and generate no create route on a JDBC store")
    void shouldKeepServiceSaveWithoutCreateRouteOnJdbc(@TempDir final Path tempDir) throws IOException {

        generate(tempDir, "@PersistJdbc\n" + INTERNAL_STACK);
    }

    @Test
    @DisplayName("Should keep the service save and generate no create route on a reactive R2DBC store")
    void shouldKeepServiceSaveWithoutCreateRouteOnR2dbc(@TempDir final Path tempDir) throws IOException {

        generate(tempDir, "@PersistR2dbc\n@ExposeReactiveRest\n" + INTERNAL_STACK);
    }

    @Test
    @DisplayName("Should still generate the create route when the save is exposed")
    void shouldGenerateCreateRouteWhenSaveIsExposed(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, List.of(paths.writeSource(SOURCE_PATH, PREAMBLE + EXPOSED_STACK + RECORD)));

        assertThat(controllers(paths)).contains(POST_MAPPING);
    }

    @Test
    @DisplayName("Should refuse a bulk save next to an internal save")
    void shouldRefuseBulkSaveAllNextToInternalSave(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final String source = PREAMBLE + "@Bulk\n" + INTERNAL_STACK + RECORD;

        final List<String> errors = STACK.compile(paths, List.of(paths.writeSource(SOURCE_PATH, source))).errors();

        assertThat(errors).anyMatch(message -> message.contains("SAVE_INTERNAL") && message.contains("SAVE_ALL"));
    }

    private static void generate(final Path tempDir, final String stackAnnotations) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, List.of(paths.writeSource(SOURCE_PATH, PREAMBLE + stackAnnotations + RECORD)));

        assertThat(paths.generated(PACKAGE_PATH + "/" + SERVICE)).exists();
        assertThat(paths.readGenerated(PACKAGE_PATH + "/" + SERVICE)).contains(SAVE_CALL);
        assertThat(controllers(paths)).isNotEmpty().doesNotContain(POST_MAPPING).doesNotContain("saveAll");
    }

    private static String controllers(final CompilationPaths paths) throws IOException {

        try (Stream<Path> files = Files.walk(paths.generatedDir())) {

            return files.filter(file -> file.getFileName().toString().endsWith(CONTROLLER))
                .map(StackProcessorInternalSaveIT::read)
                .collect(Collectors.joining("\n"));
        }
    }

    private static String read(final Path file) {

        try {

            return Files.readString(file);
        } catch (final IOException exception) {

            throw new UncheckedIOException(exception);
        }
    }
}
