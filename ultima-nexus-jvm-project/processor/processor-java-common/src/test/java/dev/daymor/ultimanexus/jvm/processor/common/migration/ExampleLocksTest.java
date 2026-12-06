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
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Recomputes the framework lines the examples' migration locks record, so a checksum written by hand is proven to be
 * the one a build writes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExampleLocksTest {

    /** The directory under which every example lives. */
    private static final String EXAMPLES = "example-project";

    /** The version the reactive example's lock gives the feature-flag script. */
    private static final int REACTIVE_FLAGS = 41;

    /** The version the reactive example's lock gives the transition-history script. */
    private static final int REACTIVE_HISTORY = 42;

    /** The version the customized example's lock gives the transition-history script. */
    private static final int CUSTOMIZED_HISTORY = 76;

    /** The transition-history token. */
    private static final String HISTORY = FrameworkTables.TRANSITION_HISTORY;

    /** The transition-history script. */
    private static final String HISTORY_SCRIPT = "create_transition_history";

    private static Path repositoryRoot() {

        Path directory = Path.of("").toAbsolutePath();

        while (!Files.isDirectory(directory.resolve(EXAMPLES))) {

            directory = directory.getParent();
        }
        return directory;
    }

    private static List<String> lockOf(final String example) throws IOException {

        return Files.readAllLines(repositoryRoot().resolve(EXAMPLES).resolve(example).resolve("migrations.lock"),
            StandardCharsets.UTF_8);
    }

    private static String line(final int version, final String tables, final String scriptName) {

        final FrameworkScript script = FrameworkTables.select(Map.of(FrameworkTables.OPTION, tables), name -> false)
            .scripts()
            .stream()
            .filter(candidate -> candidate.name().equals(scriptName))
            .findFirst()
            .orElseThrow();

        return "%03d %s%s %s".formatted(version, MigrationLock.FRAMEWORK_PREFIX, scriptName, script.checksum());
    }

    @Test
    void shouldRecordTheChecksumsTheReactiveExampleBuildWrites() throws IOException {

        assertThat(lockOf("spring/reactive/example-spring-reactive")).contains(
            line(REACTIVE_FLAGS, "feature-flags", "create_feature_flag_override"),
            line(REACTIVE_HISTORY, HISTORY, HISTORY_SCRIPT));
    }

    @Test
    void shouldRecordTheChecksumTheCustomizedExampleBuildWrites() throws IOException {

        assertThat(lockOf("spring/showcase/example-spring-customized"))
            .contains(line(CUSTOMIZED_HISTORY, HISTORY, HISTORY_SCRIPT));
    }
}
