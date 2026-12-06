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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackProcessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the application and stack processors in one real compilation and checks that their
 * migrations form a single set.
 *
 * <p>
 * Both processors register tables, so each writing its own scripts would number two series
 * from {@code V001} and emit two foreign-key scripts, a set Flyway refuses.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SharedMigrationIT {

    /** Where the generated Flyway scripts are written under the class output. */
    private static final String MIGRATION_DIR = "META-INF/db/migration";

    /** The name fragment of the script that adds every foreign key. */
    private static final String FOREIGN_KEYS = "add_foreign_keys";

    /** Java source file extension. */
    private static final String JAVA = ".java";

    /** Compiles every fixture with the stack and application processors, without a source path. */
    private static final ProcessorCompilation COMPILATION
        = ProcessorCompilation.of(StackProcessor.class, ApplicationProcessor.class).withoutSourcePath();

    /** A Flyway versioned script name, capturing its version. */
    private static final Pattern VERSION = Pattern.compile("V(\\d+)__.+\\.sql");

    /** The package and the imports every fixture needs. */
    private static final String PREAMBLE
        = "package test.shop;\n\n" + "import java.util.UUID;\n" + "import org.jspecify.annotations.Nullable;\n";

    /** How each stack fixture declares its identity. */
    private static final String IDENTIFIABLE = "    implements Identifiable<UUID> {\n\n";

    /** Package and imports shared by the stack fixtures. */
    private static final String STACK_IMPORTS = PREAMBLE
        + "import java.util.Set;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n";

    /** The identity ordering every fixture record must declare, and its closing brace. */
    private static final String COMPARE_TO = "    @Override\n"
        + "    public int compareTo(final Identifiable<UUID> other) {\n        return 0;\n    }\n}\n";

    /** An application declaring one entity of its own. */
    private static final String SHOP = PREAMBLE
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateApplication;\n\n"
        + "@GenerateApplication\npublic interface Shop {\n\n"
        + "    record Product(@Nullable UUID id, String name) {}\n}\n";

    /** A standalone stack entity linked many-to-many to {@link #COURSE}. */
    private static final String STUDENT = STACK_IMPORTS
        + "@GenerateStack\npublic record Student(\n"
        + "    @Nullable UUID id, @Nullable String name,\n"
        + "    @Relationship(type = RelationshipType.MANY_TO_MANY) @Nullable Set<Course> courses)\n"
        + IDENTIFIABLE
        + COMPARE_TO;

    /** The link target of {@link #STUDENT}. */
    private static final String COURSE = STACK_IMPORTS
        + "@GenerateStack\npublic record Course(@Nullable UUID id, @Nullable String title)\n"
        + IDENTIFIABLE
        + COMPARE_TO;

    @Test
    void shouldNumberOneContiguousSeriesWhenApplicationAndStackEntitiesCompileTogether(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource("Shop" + JAVA, SHOP);
        paths.writeSource("Student" + JAVA, STUDENT);
        paths.writeSource("Course" + JAVA, COURSE);

        // Act
        final CompilationResult result = COMPILATION.compileAll(paths);

        // Assert
        final List<String> scripts = scriptsIn(paths.output(MIGRATION_DIR));

        assertThat(versionsOf(scripts))
            .containsExactlyElementsOf(IntStream.rangeClosed(1, scripts.size()).boxed().toList());
        assertThat(scripts).filteredOn(script -> script.contains(FOREIGN_KEYS)).hasSize(1);
        assertThat(scripts.getLast()).contains(FOREIGN_KEYS);
        assertThat(scripts).anyMatch(script -> script.endsWith("__create_product.sql"))
            .anyMatch(script -> script.endsWith("__create_student.sql"))
            .anyMatch(script -> script.endsWith("__create_student_course.sql"));
        assertThat(result.diagnostics()).noneMatch(diagnostic -> diagnostic.getMessage(null).contains(MIGRATION_DIR));
    }

    // Sorted by version, so the last entry is the script Flyway applies last.
    private static List<String> scriptsIn(final Path dir) throws IOException {

        try (Stream<Path> scripts = Files.list(dir)) {

            return scripts.map(script -> script.toFile().getName())
                .sorted((left, right) -> Integer.compare(versionOf(left), versionOf(right)))
                .toList();
        }
    }

    private static List<Integer> versionsOf(final List<String> scripts) {

        return scripts.stream().map(SharedMigrationIT::versionOf).toList();
    }

    private static int versionOf(final String script) {

        final Matcher matcher = VERSION.matcher(script);
        assertThat(matcher.matches()).as("Flyway script name %s", script).isTrue();
        return Integer.parseInt(matcher.group(1));
    }
}
