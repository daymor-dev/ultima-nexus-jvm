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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the checked-in Kotlin fixtures of an entity with an ordered-children editor - its client, state holder and
 * screens - to the generators that produce them.
 *
 * <p>
 * The multiplatform frontend runtime holds a copy of the real generator output for a parent whose collection declares
 * the editor and compiles it, runs the state holder against a stand-in client, and so proves the emitted Kotlin is
 * valid and does what the editor promises. That proof is worth nothing once the copy drifts, so these compare it with
 * the live generators: the fixture is the generator's output modulo the documented substitutions.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeChildrenEditorFixtureDriftTest {

    /** The body type as the fixtures name it. */
    private static final String ENTITY = "ShelfEntity";

    /** The body type as the generators name it. */
    private static final String QUALIFIED_ENTITY = "com.example.library.ShelfEntity";

    /** The route and service of the fixture entity. */
    private static final String SHELVES = "shelves";

    /** The system property naming the working directory the fixtures are resolved from. */
    private static final String USER_DIR_PROPERTY = "user.dir";

    /** The package the checked-in fixtures live in. */
    private static final String FIXTURE_PACKAGE = "dev.daymor.ultimanexus.kmp.frontend.shelf";

    /** Where the checked-in fixtures live, relative to any ancestor of the working directory. */
    private static final String FIXTURE_DIRECTORY
        = "kmp/kmp-frontend/src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/frontend/shelf/";

    /** The package the checked-in client fixture lives in. */
    private static final String CLIENT_FIXTURE_PACKAGE = "dev.daymor.ultimanexus.kmp.client.generated";

    /** Where the checked-in client fixture lives, relative to any ancestor of the working directory. */
    private static final String CLIENT_FIXTURE_DIRECTORY
        = "kmp/kmp-client/src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/client/generated/";

    /** What to do when a fixture no longer matches the generator; the file name is the argument. */
    private static final String REGENERATE_HINT = "regenerate kmp-frontend's checked-in %s when the template changes";

    /** The package declaration keyword. */
    private static final String PACKAGE_KEYWORD = "package ";

    /** The import the dropped state-holder import sorts directly before. */
    private static final String STATE_HOLDER_IMPORT_ANCHOR = "import dev.daymor.ultimanexus.kmp.frontend.LoadState\n";

    /** The cross-package state-holder import the generator emits and the fixture drops. */
    private static final String STATE_HOLDER_IMPORT = "import com.example.library.frontend.compose.ShelfScreenState\n";

    /** The generated state holder's file name. */
    private static final String STATE_FILE = "ShelfScreenState.kt";

    /** The generated client's file name. */
    private static final String CLIENT_FILE = "ShelfClient.kt";

    /** The generated screens' file name. */
    private static final String SCREENS_FILE = "DefaultShelfScreens.kt";

    @Test
    void shouldMatchTheCheckedInStateHolderSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final ComposeStateGenerator generator
            = new ComposeStateGenerator(ChildrenEditorFixtures.shelfWithEditor(), view(), StoreFileConfigs.none());

        // The fixture is verbatim generator output modulo its package and the client and body type names flattened into
        // the fixture's own package. Applying them in reverse must reproduce the output exactly.
        final String expected = fixture(FIXTURE_DIRECTORY, STATE_FILE)
            .replace(PACKAGE_KEYWORD + FIXTURE_PACKAGE, PACKAGE_KEYWORD + generator.packageName())
            .replace("ShelfClient", "com.example.library.client.kmp.ShelfClient")
            .replace(ENTITY, QUALIFIED_ENTITY);

        assertThat(generator.generate()).as(REGENERATE_HINT, STATE_FILE).isEqualTo(expected);
    }

    @Test
    void shouldMatchTheCheckedInScreensSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final ComposeScreenGenerator generator
            = new ComposeScreenGenerator(ChildrenEditorFixtures.shelfWithEditor(), view(), StoreFileConfigs.none());

        // The screens and the state holder share one package in the fixture, so the cross-package import is what
        // differs.
        final String expected = fixture(FIXTURE_DIRECTORY, SCREENS_FILE)
            .replace(PACKAGE_KEYWORD + FIXTURE_PACKAGE, PACKAGE_KEYWORD + generator.packageName())
            .replace(STATE_HOLDER_IMPORT_ANCHOR, STATE_HOLDER_IMPORT + STATE_HOLDER_IMPORT_ANCHOR);

        assertThat(generator.generate()).as(REGENERATE_HINT, SCREENS_FILE).isEqualTo(expected);
    }

    @Test
    void shouldMatchTheCheckedInClientSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final KmpClientGenerator generator = new KmpClientGenerator(ChildrenEditorFixtures.shelfWithEditor(), SHELVES,
            "", QueryConfig.disabled(), ProjectionConfig.disabled(), ClientCapabilities.none());

        // The body type is flattened into the fixture's own package, which is the only difference from the output.
        final String expected = fixture(CLIENT_FIXTURE_DIRECTORY, CLIENT_FILE)
            .replace(PACKAGE_KEYWORD + CLIENT_FIXTURE_PACKAGE, PACKAGE_KEYWORD + generator.packageName())
            .replace(ENTITY, QUALIFIED_ENTITY);

        assertThat(generator.generate()).as(REGENERATE_HINT, CLIENT_FILE).isEqualTo(expected);
    }

    private static String fixture(final String directoryName, final String fileName) throws IOException {

        Path directory = Path.of(System.getProperty(USER_DIR_PROPERTY)).toAbsolutePath();

        while (directory != null) {

            final Path candidate = directory.resolve(directoryName + fileName);

            if (Files.exists(candidate)) {

                return Files.readString(candidate, StandardCharsets.UTF_8);
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException(
            "The checked-in fixture was not found above " + System.getProperty(USER_DIR_PROPERTY));
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(SHELVES,
            List.of(FrontendFieldModel.of("title", "Title", ClassName.get(String.class), false, true, true)), false,
            Set.of(FrontendViewModel.COMPOSE), false);
    }
}
