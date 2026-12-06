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
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the checked-in Kotlin fixtures to the generators that produce them.
 *
 * <p>
 * The multiplatform frontend runtime holds a copy of real generator output and
 * compiles it, which is the only proof the emitted Kotlin is valid Kotlin. That
 * proof is worth nothing once the copy drifts, so these compare it against the
 * live template. Both halves are pinned: the generated screens, and the
 * write-once file that declares the names navigation calls — a fixture set
 * holding only the generated half does not compile.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeFixtureDriftTest {

    /** The system property naming the working directory the fixture is resolved from. */
    private static final String USER_DIR_PROPERTY = "user.dir";

    /** The package the checked-in fixtures are flattened into. */
    private static final String FIXTURE_PACKAGE = "dev.daymor.ultimanexus.kmp.frontend.generated";

    /** What to do when a fixture no longer matches the generator; the file name is the argument. */
    private static final String REGENERATE_HINT = "regenerate kmp-frontend's checked-in %s when the template changes";

    /** The package declaration keyword, repeated across both fixtures' substitutions. */
    private static final String PACKAGE_KEYWORD = "package ";

    /** Where the checked-in fixtures live, relative to any ancestor of the working directory. */
    private static final String FIXTURE_DIRECTORY
        = "kmp/kmp-frontend/src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/frontend/generated/";

    /** File name of the write-once file delegating to the generated screens. */
    private static final String OWNER_FILE_NAME = "TicketScreens.kt";

    /** File name of the generated screens the write-once file delegates to. */
    private static final String SCREENS_FILE_NAME = ComposeScreenGenerator.DEFAULT_PREFIX + OWNER_FILE_NAME;

    /** The checked-in copy of the generated screens. */
    private static final String SCREENS_FIXTURE = FIXTURE_DIRECTORY + SCREENS_FILE_NAME;

    /** The checked-in copy of the write-once file delegating to them. */
    private static final String OWNER_FIXTURE = FIXTURE_DIRECTORY + OWNER_FILE_NAME;

    /** File name of the generated theme every screen reads its colours from. */
    private static final String THEME_FILE_NAME = "AppTheme.kt";

    /** The checked-in copy of the generated theme. */
    private static final String THEME_FIXTURE = FIXTURE_DIRECTORY + THEME_FILE_NAME;

    /** The import the dropped state-holder import sorts directly before. */
    private static final String STATE_HOLDER_IMPORT_ANCHOR = "import dev.daymor.ultimanexus.kmp.frontend.LoadState\n";

    /** The cross-package state-holder import the generator emits and the fixture drops. */
    private static final String STATE_HOLDER_IMPORT = "import com.example.support.frontend.compose.TicketScreenState\n";

    /** The import the write-once file's cross-package screen imports sort directly before. */
    private static final String OWNER_IMPORT_ANCHOR = "import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles\n";

    /** The generated-screen imports the fixture drops, holding both halves in one package. */
    private static final String OWNER_DEFAULT_IMPORTS
        = "import com.example.support.frontend.compose.generated.DefaultTicketDetailScreen\n"
            + "import com.example.support.frontend.compose.generated.DefaultTicketFormScreen\n"
            + "import com.example.support.frontend.compose.generated.DefaultTicketListScreen\n";

    /** The source package of the fixture entity. */
    private static final String TICKET_PACKAGE = "com.example.support";

    /** The fixture entity simple name. */
    private static final String TICKET_ENTITY = "Ticket";

    /** The fixture entity API path. */
    private static final String TICKETS_PATH = "tickets";

    /** The inheritance strategy of the fixture entity. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The discriminator column of the fixture entity. */
    private static final String DISCRIMINATOR = "dtype";

    /** The fixture entity's write-restricted, required field. */
    private static final String TITLE = "title";

    /** The id type of the fixture entity. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldMatchTheCheckedInRuntimeFixtureSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final ComposeScreenGenerator generator
            = new ComposeScreenGenerator(ticketMetadata(), ticketView(), StoreFileConfigs.none());
        final String fixture = Files.readString(fixturePath(SCREENS_FIXTURE), StandardCharsets.UTF_8);

        // The fixture is verbatim generator output modulo two documented substitutions: its package,
        // and the state-holder import the generator emits across packages but the fixture does not
        // need, because it holds the state holder in the same package. Applying both in reverse must
        // reproduce the generator's output exactly -- anything else means the fixture drifted from
        // the template and no longer proves it compiles.
        final String expected
            = fixture.replace(PACKAGE_KEYWORD + FIXTURE_PACKAGE, PACKAGE_KEYWORD + generator.packageName())
                .replace(STATE_HOLDER_IMPORT_ANCHOR, STATE_HOLDER_IMPORT + STATE_HOLDER_IMPORT_ANCHOR);

        assertThat(generator.generate()).as(REGENERATE_HINT, SCREENS_FILE_NAME).isEqualTo(expected);
    }

    @Test
    void shouldMatchTheCheckedInOwnerFixtureSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final ComposeScreenOwnerGenerator generator
            = new ComposeScreenOwnerGenerator(ticketMetadata(), StoreFileConfigs.none());

        // The write-once file is checked in beside the generated screens it delegates to, because
        // navigation calls the un-prefixed names this file declares -- so a fixture set holding only
        // the generated half does not compile, which is how a frozen copy of this file stayed broken.
        // Both are flattened into one package here, so the cross-package import is what differs.
        final String expected = Files.readString(fixturePath(OWNER_FIXTURE), StandardCharsets.UTF_8)
            .replace(PACKAGE_KEYWORD + FIXTURE_PACKAGE, PACKAGE_KEYWORD + generator.packageName())
            .replace(OWNER_IMPORT_ANCHOR, OWNER_DEFAULT_IMPORTS + OWNER_IMPORT_ANCHOR);

        assertThat(generator.generate()).as(REGENERATE_HINT, OWNER_FILE_NAME).isEqualTo(expected);
    }

    // The theme had no checked-in fixture at all, so nothing ever compiled it: the generator emitted
    // an import of the framework's own appearance helper and a typo there would have shipped. This
    // pins it the same way the screens are pinned.
    @Test
    void shouldMatchTheCheckedInThemeFixtureSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final ComposeThemeGenerator generator = new ComposeThemeGenerator(FIXTURE_PACKAGE, Map.of());

        final String expected = Files.readString(fixturePath(THEME_FIXTURE), StandardCharsets.UTF_8)
            .replace(PACKAGE_KEYWORD + FIXTURE_PACKAGE, PACKAGE_KEYWORD + generator.packageName());

        assertThat(generator.generate()).as(REGENERATE_HINT, THEME_FILE_NAME).isEqualTo(expected);
    }

    private static Path fixturePath(final String relativePath) {

        Path directory = Path.of(System.getProperty(USER_DIR_PROPERTY)).toAbsolutePath();

        while (directory != null) {

            final Path candidate = directory.resolve(relativePath);

            if (Files.exists(candidate)) {

                return candidate;
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException(
            "The checked-in fixture was not found above " + System.getProperty(USER_DIR_PROPERTY));
    }

    private static FrontendViewModel ticketView() {

        return FrontendViewModel.of(TICKETS_PATH,
            List.of(FrontendFieldModel.of(TITLE, "Title", ClassName.get(String.class), false, true, true),
                FrontendFieldModel.of("priority", "Priority", TypeName.INT, false, true, false),
                FrontendFieldModel.of("urgent", "Urgent", TypeName.BOOLEAN, false, true, false)),
            false, Set.of(FrontendViewModel.COMPOSE), false);
    }

    // The title is write-restricted and required, so the compiled fixture carries the per-viewer
    // input gate, the required marker and the blocked-create notice -- the generated Kotlin a restricted
    // field adds would otherwise never be compiled.
    private static EntityMetadata ticketMetadata() {

        final SecurityConfig bare = SecurityConfig.bare();
        final SecurityConfig security
            = new SecurityConfig(true, bare.roleMatrix(), bare.preAuth(), true, bare.csrfMode(), bare.cors(),
                Map.of(TITLE, new RestrictedFieldConfig(List.of("AGENT"), false, true, MaskStrategy.EXCLUDE)));
        final DtoContext defaults = DtoContext.DEFAULT;

        return EntityMetadata.builder()
            .naming(TICKET_PACKAGE, TICKET_ENTITY, ClassName.get(TICKET_PACKAGE, TICKET_ENTITY),
                ClassName.get(TICKET_PACKAGE, TICKET_ENTITY + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor(TITLE, ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), TICKETS_PATH)
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .dtoContext(new DtoContext(defaults.dtoConfig(), defaults.naming(), security, defaults.observedConfig(),
                defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig()))
            .build();
    }
}
