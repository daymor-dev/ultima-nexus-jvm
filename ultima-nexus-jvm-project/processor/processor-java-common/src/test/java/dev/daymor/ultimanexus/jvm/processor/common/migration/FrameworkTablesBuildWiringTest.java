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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins where the {@code frameworkTables} option is passed: to {@code compileJava} only, in the examples that use it
 * and in the documentation that shows how.
 *
 * <p>
 * Only the main compilation runs the processor that generates the migration. The processors of a test source set do
 * not declare the option, so javac reports it there as unrecognized, and a build compiled with {@code -Werror} fails
 * on that warning. Declaring the option in the test processors would make a misplaced option pass silently, so the
 * option belongs to the one task that consumes it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkTablesBuildWiringTest {

    /** The directory under which every example lives. */
    private static final String EXAMPLES = "example-project";

    /** The task the option belongs to. */
    private static final String MAIN_COMPILE = "tasks.named<JavaCompile>(\"compileJava\")";

    private static Path repositoryRoot() {

        Path directory = Path.of("").toAbsolutePath();

        while (!Files.isDirectory(directory.resolve(EXAMPLES))) {

            directory = directory.getParent();
        }
        return directory;
    }

    private static void assertOptionOnlyOnMainCompile(final Path file) throws IOException {

        final List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        int options = 0;

        for (int index = 0; index < lines.size(); index++) {

            if (lines.get(index).contains("-A" + FrameworkTables.OPTION)) {

                options++;
                int task = index;

                while (task > 0 && !lines.get(task).startsWith("tasks.")) {

                    task--;
                }
                assertThat(lines.get(task)).as("the task passing the option in %s", file.getFileName())
                    .startsWith(MAIN_COMPILE);
            }
        }
        assertThat(options).as("uses of the option in %s", file.getFileName()).isPositive();
    }

    @Test
    void shouldPassTheOptionToMainCompileOnlyInTheReactiveExample() throws IOException {

        assertOptionOnlyOnMainCompile(
            repositoryRoot().resolve(EXAMPLES).resolve("spring/reactive/example-spring-reactive/build.gradle.kts"));
    }

    @Test
    void shouldPassTheOptionToMainCompileOnlyInTheCustomizedExample() throws IOException {

        assertOptionOnlyOnMainCompile(
            repositoryRoot().resolve(EXAMPLES).resolve("spring/showcase/example-spring-customized/build.gradle.kts"));
    }

    @Test
    void shouldShowMainCompileOnlyInTheDocumentedSnippet() throws IOException {

        assertOptionOnlyOnMainCompile(repositoryRoot().resolve("docs/modules/processors/pages/migrations.adoc"));
    }
}
