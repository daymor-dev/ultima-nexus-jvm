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
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests run through the real Java compiler: a Spring Data JDBC entity with a to-one relationship is
 * accepted whether or not a DTO is generated for it.
 *
 * <p>
 * The harness runs {@code -proc:only} on the test classpath, which holds no Spring Data JDBC, MapStruct or web stack:
 * the generated sources import roughly twenty libraries and most of the framework runtime, so a clean compile cannot
 * be asserted here. These tests assert that no diagnostic refuses the association and that the generated entity
 * carries the typed id reference and the patch applier is generated. The generated sources are compiled and exercised
 * by
 * {@code example-spring-persistence-jdbc} (Dock and Mooring).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorJdbcRelationshipIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PKG_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA = ".java";

    /** The referenced entity. */
    private static final String DOCK = "Dock";

    /** The referencing entity. */
    private static final String MOORING = "Mooring";

    /** The annotation a diagnostic refusing the combination would name. */
    private static final String PERSIST_JDBC = "PersistJdbc";

    /** The typed id reference a diagnostic about the association would name. */
    private static final String AGGREGATE_REFERENCE = "AggregateReference";

    /** The components of the referenced entity, which declares no relationship. */
    private static final String PLAIN_COMPONENTS = "    @Nullable UUID id,\n    @Nullable String name\n";

    /** The generated entity of the referencing record. */
    private static final String ENTITY_PATH = PKG_PATH + "/MooringEntity.java";

    /** The generated patch applier of the referencing record. */
    private static final String PATCH_APPLIER_PATH = PKG_PATH + "/MooringPatchApplier.java";

    /** The field the generated entity holds the to-one association in. */
    private static final String ENTITY_FIELD = "AggregateReference<DockEntity, UUID> dock;";

    /** The split DTO mode. */
    private static final String SPLIT = "SPLIT";

    /** The components of the referencing entity. */
    private static final String MOORING_COMPONENTS
        = "    @Nullable UUID id,\n    @Nullable String name,\n    @Relationship @Nullable Dock dock\n";

    @Test
    @DisplayName("Should accept a JDBC entity with a to-one relationship and a split DTO")
    void shouldAcceptToOneRelationshipWithSplitDto(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        assertThat(compile(paths, SPLIT, MOORING_COMPONENTS)).noneMatch(StackProcessorJdbcRelationshipIT::refuses);
        assertThat(paths.readGenerated(ENTITY_PATH)).contains(ENTITY_FIELD);
        assertThat(paths.generated(PATCH_APPLIER_PATH)).exists();
    }

    @Test
    @DisplayName("Should accept a JDBC entity with a to-one relationship and no generated DTO")
    void shouldAcceptToOneRelationshipWithoutDto(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        assertThat(compile(paths, "NONE", MOORING_COMPONENTS)).noneMatch(StackProcessorJdbcRelationshipIT::refuses);
        assertThat(paths.readGenerated(ENTITY_PATH)).contains(ENTITY_FIELD);
    }

    @Test
    @DisplayName("Should accept a JDBC entity with a split DTO and no relationship")
    void shouldAcceptSplitDtoWithoutRelationship(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        assertThat(compile(paths, SPLIT, PLAIN_COMPONENTS)).noneMatch(StackProcessorJdbcRelationshipIT::refuses);
        assertThat(paths.readGenerated(ENTITY_PATH)).doesNotContain(AGGREGATE_REFERENCE);
    }

    private static boolean refuses(final String error) {

        return error.contains(PERSIST_JDBC) || error.contains(AGGREGATE_REFERENCE) || error.contains("'dock'");
    }

    private static
        List<String> compile(final CompilationPaths paths, final String dtoMode, final String mooringComponents)
            throws IOException {

        paths.writeSource(PKG_PATH + "/" + DOCK + JAVA, source(DOCK, PLAIN_COMPONENTS, dtoMode));
        paths.writeSource(PKG_PATH + "/" + MOORING + JAVA, source(MOORING, mooringComponents, dtoMode));
        final List<Diagnostic<? extends JavaFileObject>> diagnostics
            = STACK
                .compile(paths, paths.sourceDir().resolve(PKG_PATH + "/" + DOCK + JAVA),
                    paths.sourceDir().resolve(PKG_PATH + "/" + MOORING + JAVA))
                .diagnostics();
        return diagnostics.stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .map(diagnostic -> diagnostic.getMessage(Locale.ROOT))
            .toList();
    }

    private static String source(final String name, final String components, final String dtoMode) {

        return "package test.model;\n\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n\n"
            + "@GenerateStack\n"
            + "@PersistJdbc"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode."
            + dtoMode
            + ")\n"
            + "public record "
            + name
            + "(\n"
            + components
            + ") {\n}\n";
    }
}
