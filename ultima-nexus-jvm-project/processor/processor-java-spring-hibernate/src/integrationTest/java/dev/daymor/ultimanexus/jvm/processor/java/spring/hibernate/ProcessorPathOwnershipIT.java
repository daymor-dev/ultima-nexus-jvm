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

package dev.daymor.ultimanexus.jvm.processor.java.spring.hibernate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that every generated type has exactly one owner when the whole
 * processor path runs over one compilation.
 *
 * <p>
 * No {@code -processor} option is passed, so the compiler discovers every
 * processor the bundle's modules register — as a consumer's build does. Each
 * of them is invoked for every annotation and claims none, so a trigger that
 * two registered processors both handled would have its type generated twice,
 * which the compiler reports as an attempt to recreate a file. Entity-only
 * types and a full stack are compiled together because their entities come
 * from different generators, and an entity-only interface additionally gets
 * a domain model from a third.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProcessorPathOwnershipIT {

    /** Every registered processor, discovered as a consumer's build discovers them. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.discovered().withoutSourcePath();

    /** The package every source declares. */
    private static final String PACKAGE_PATH = "test/model";

    /** The package line every source opens with. */
    private static final String PACKAGE_LINE = "package test.model;\n\n";

    /** The imports every source needs. */
    private static final String IMPORTS = "import java.util.UUID;\n" + "import org.jspecify.annotations.Nullable;\n";

    /** The annotation line an entity-only source carries. */
    private static final String GENERATE_ENTITY = "@GenerateEntity\n";

    /** An entity generated on its own, without a stack. */
    private static final String DEPOT_SOURCE = PACKAGE_LINE
        + IMPORTS
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n\n"
        + GENERATE_ENTITY
        + "public record Depot(@Nullable UUID id, String name) {}\n";

    /**
     * An entity-only interface, which the entity generator implements as an
     * entity and the model generator as a plain domain model.
     */
    private static final String WAREHOUSE_SOURCE = PACKAGE_LINE
        + IMPORTS
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n"
        + GENERATE_ENTITY
        + "public interface Warehouse extends Identifiable<UUID> {\n\n"
        + "    @Nullable\n"
        + "    String getCode();\n"
        + "}\n";

    /** An entity generated with its whole stack. */
    private static final String CRATE_SOURCE = PACKAGE_LINE
        + IMPORTS
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n\n"
        + "@GenerateStack\n"
        + "public record Crate(@Nullable UUID id, String label) {}\n";

    @Test
    @DisplayName("Should generate each entity exactly once when every registered processor runs")
    void shouldGenerateEachEntityOnceWhenEveryRegisteredProcessorRuns(@TempDir final Path tempDir) throws IOException {

        final Compilation compilation = compile(tempDir);

        assertThat(compilation).isEqualTo(
            new Compilation(List.of(), List.of("CrateEntity.java", "DepotEntity.java", "WarehouseEntity.java")));
    }

    private static Compilation compile(final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path depot = paths.writeSource(PACKAGE_PATH + "/Depot.java", DEPOT_SOURCE);
        final Path crate = paths.writeSource(PACKAGE_PATH + "/Crate.java", CRATE_SOURCE);
        final Path warehouse = paths.writeSource(PACKAGE_PATH + "/Warehouse.java", WAREHOUSE_SOURCE);

        final CompilationResult result = COMPILATION.compile(paths, depot, crate, warehouse);

        // Only what a processor reports against the inputs counts. The generated sources are never compiled
        // here, so javac's unresolved-symbol reports on them say nothing about which processor owns a file,
        // while a second write of the same type is reported against the input it was generated from.
        final List<String> errors = result.diagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .filter(diagnostic -> isInput(diagnostic.getSource(), paths.sourceDir()))
            .map(diagnostic -> diagnostic.getMessage(null))
            .toList();
        return new Compilation(errors, entityFiles(paths.generatedDir()));
    }

    private static boolean isInput(@Nullable final JavaFileObject source, final Path sources) {

        return source != null && Path.of(source.toUri()).startsWith(sources);
    }

    private static List<String> entityFiles(final Path generated) throws IOException {

        try (Stream<Path> files = Files.walk(generated)) {

            return files.map(Path::getFileName)
                .map(String::valueOf)
                .filter(name -> name.endsWith("Entity.java"))
                .sorted()
                .toList();
        }
    }

    /**
     * What one compilation produced.
     *
     * @param errors   the error diagnostics, in report order
     * @param entities the generated entity source file names, sorted, one per
     *                 generated file
     */
    private record Compilation(List<String> errors, List<String> entities) {

        /**
         * Copies the lists defensively.
         *
         * @param errors   the error diagnostics
         * @param entities the generated entity file names
         */
        Compilation {

            errors = List.copyOf(errors);
            entities = List.copyOf(entities);
        }
    }
}
