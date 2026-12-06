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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinImportOrganizer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the checked-in composition root of {@code kmp-shell}'s tests to what the shell generator emits.
 *
 * <p>
 * The gated, offline variant of the composition root is the one no example compiles, because no example runs an account
 * server. A copy of the generator's output sits in {@code kmp-shell}'s test sources beside stand-ins for the entity
 * generators' output, so compiling that module's tests compiles the generated source against the real runtime. This
 * test
 * is what keeps the copy honest: when the template changes the copy must be regenerated, or this fails.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeShellFixtureDriftTest {

    /** The system property naming the working directory the fixture is resolved from. */
    private static final String USER_DIR_PROPERTY = "user.dir";

    /** Where the checked-in copy lives, relative to any ancestor of the working directory. */
    private static final String FIXTURE = "kmp/kmp-shell/src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/shell/"
        + "fixture/frontend/compose/NotesApp.kt";

    /** The package of the copy of the composition root. */
    private static final String COMPOSE_PACKAGE = "dev.daymor.ultimanexus.kmp.shell.fixture.frontend.compose";

    /**
     * The package the stand-in offline bundle is in, apart from the composition root as it is in a real application.
     */
    private static final String BUNDLE_PACKAGE = "dev.daymor.ultimanexus.kmp.shell.fixture.bundle";

    /** The package the stand-ins and the copy share. */
    private static final String FIXTURE_PACKAGE = "dev.daymor.ultimanexus.kmp.shell.fixture";

    @Test
    void shouldMatchTheCheckedInCompositionRootSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final ComposeShellModel model = new ComposeShellModel("Notes",
            new ComposeShellModel.Layout(FIXTURE_PACKAGE, COMPOSE_PACKAGE, BUNDLE_PACKAGE), null,
            new ComposeShellModel.Access(true, null), null, List.of(FIXTURE_PACKAGE + ".client.kmp.NoteClient"),
            List.of(new ComposeShellModel.Screens(FIXTURE_PACKAGE, "Note", true, false, false)));
        final ComposeShellGenerator generator = new ComposeShellGenerator(model);

        assertThat(KotlinImportOrganizer.organize(generator.render(ComposeShellGenerator.APP_TEMPLATE)))
            .as("regenerate kmp-shell's checked-in NotesApp.kt when the template changes")
            .isEqualTo(Files.readString(fixturePath(), StandardCharsets.UTF_8));
    }

    private static Path fixturePath() {

        Path directory = Path.of(System.getProperty(USER_DIR_PROPERTY)).toAbsolutePath();

        while (directory != null) {

            final Path candidate = directory.resolve(FIXTURE);

            if (Files.exists(candidate)) {

                return candidate;
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException(
            "The checked-in fixture was not found above " + System.getProperty(USER_DIR_PROPERTY));
    }
}
