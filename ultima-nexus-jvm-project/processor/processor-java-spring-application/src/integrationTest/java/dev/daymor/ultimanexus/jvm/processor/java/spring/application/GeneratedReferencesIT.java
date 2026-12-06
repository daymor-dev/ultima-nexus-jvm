/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compiles the shapes of the annotation example's inner entities through the application processor and proves every
 * model, request, response and mapper type the generated sources name is itself generated.
 *
 * <p>
 * A generator that derives those names from a different topology than the one the entity was read with leaves a
 * reference nobody declares, which only the compiler of the consuming application would report. The check needs no
 * framework class path: it compares the names the generated files use with the files the processor wrote.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GeneratedReferencesIT {

    /** Compiles every fixture with the application processor, without a source path. */
    private static final ProcessorCompilation COMPILATION
        = ProcessorCompilation.of(ApplicationProcessor.class).withoutSourcePath();

    /** The extension of a source file. */
    private static final String JAVA = ".java";

    /** The names a topology-derived reference ends with. */
    private static final Pattern DERIVED_NAME = Pattern.compile(
        "\\b(?:Company|Tag|Vehicle|Car|Truck)(?:Model|Request|Response|PatchRequest|EntityMapper|DtoMapper)\\b");

    @Test
    void shouldGenerateEveryDerivedTypeTheGeneratedSourcesNameWhenInnerEntitiesAreStacksOrPlain(
        @TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource("Shop.java", shop());

        // Act
        COMPILATION.compileAll(paths);

        // Assert
        assertThat(dangling(paths.generatedDir())).as("derived types named by generated sources that nobody generates")
            .isEmpty();
    }

    private static List<String> dangling(final Path generated) throws IOException {

        final Set<String> declared = new HashSet<>();
        final List<String> missing = new ArrayList<>();

        try (Stream<Path> walk = Files.walk(generated)) {

            final List<Path> files = walk.filter(file -> file.toString().endsWith(JAVA)).toList();

            for (final Path file: files) {

                declared.add(file.getFileName().toString().replace(JAVA, ""));
            }

            for (final Path file: files) {

                final Matcher matcher = DERIVED_NAME.matcher(Files.readString(file));

                while (matcher.find()) {

                    if (!declared.contains(matcher.group())) {

                        missing.add(file.getFileName() + " -> " + matcher.group());
                    }
                }
            }
        }
        return missing.stream().distinct().sorted().toList();
    }

    private static String shop() {

        return String.join("\n", "package test.shop;", "import java.util.Set;", "import java.util.UUID;",
            "import org.jspecify.annotations.Nullable;", "import dev.daymor.ultimanexus.jvm.annotation.*;",
            "@GenerateApplication(@EntityConfig(versioned = true, auditable = true, softDelete = true))",
            "public interface Shop {",
            "    @Patch(allowed = {PatchStrategy.MERGE_DTO, PatchStrategy.JSON_PATCH, PatchStrategy.MERGE_PATCH})",
            "    record Company(@Nullable UUID id, String name, @Relationship(type = RelationshipType.MANY_TO_MANY,"
                + " patchable = true) @Nullable Set<Tag> tags) {}",
            "    record Tag(@Nullable UUID id, String label) {}",
            "    @GenerateStack(entity = @EntityConfig(inheritance = @InheritanceConfig("
                + "strategy = InheritanceStrategy.SINGLE_TABLE)))",
            "    record Vehicle(@Nullable UUID id, String make) {}",
            "    @GenerateStack(entity = @EntityConfig(inheritance = @InheritanceConfig(discriminatorValue = \"CAR\","
                + " parent = Vehicle.class)))",
            "    record Car(@Nullable UUID id, @Nullable String make, int doors) {}", "}");
    }
}
