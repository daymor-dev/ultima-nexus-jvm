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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ClientDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ComposeOutput;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldListing;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldSurface;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OfflineMode;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@code @GenerateFrontend(screens = false)} on the Compose emitter.
 *
 * <p>
 * An application that draws its own screens still wants the state holder and the offline repository, and does not want
 * the list, detail and form screens, the navigation graph, the screen file scaffolded once for it to edit, or the theme
 * those share: they are code it compiles and never calls. These tests pin that exactly those are left out, that the
 * logic layer is not, and that the option is a note rather than silent where it cannot apply.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeScreensOptionTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Ticket";

    /** The entity's lower-case name, used as its client directive and table. */
    private static final String LOWER_NAME = "ticket";

    /** The entity's REST path. */
    private static final String PATH = "/tickets";

    /** The suffix of a generated screens file. */
    private static final String SCREENS_FILE = "Screens.kt";

    /** The fragment of the navigation graph's file name. */
    private static final String NAVIGATION = "Routes";

    /** The suffix of the generated state holder's file. */
    private static final String STATE_FILE = "ScreenState.kt";

    /** The UUID id type the entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    /** The entity's attachments: one, so the screens draw the attachment sections. */
    private static final StoreFileConfigs STORING
        = StoreFileConfigs.of(StoreFileConfig.single("", "", List.of(), FileDisposition.AUTO));

    @Test
    void shouldWriteTheScreensByDefault(@TempDir final Path root) throws IOException {

        final ComposeThemeEmitter themes = new ComposeThemeEmitter();

        ComposeFrontendEmitter.emit(metadata(true), view(), STORING, environment(root), themes,
            ClientCapabilities.none());

        assertThat(written(root)).anyMatch(name -> name.endsWith(SCREENS_FILE))
            .anyMatch(name -> name.endsWith(STATE_FILE))
            .anyMatch(name -> name.contains(NAVIGATION));
        assertThat(themes.isEmpty()).as("the screens share a theme").isFalse();
    }

    @Test
    void shouldWriteOnlyTheStateHolderWhenScreensAreOff(@TempDir final Path root) throws IOException {

        final ComposeThemeEmitter themes = new ComposeThemeEmitter();

        ComposeFrontendEmitter.emit(metadata(false), view(OfflineMode.NONE, false), STORING, environment(root), themes,
            ClientCapabilities.none());

        assertThat(written(root)).singleElement().asString().endsWith(STATE_FILE);
        assertThat(themes.isEmpty()).as("no screens, so no theme to write for them").isTrue();
    }

    @Test
    void shouldKeepTheOfflineRepositoryWhenScreensAreOff(@TempDir final Path root) throws IOException {

        final ComposeThemeEmitter themes = new ComposeThemeEmitter();

        ComposeFrontendEmitter.emit(metadata(false), view(OfflineMode.SYNCED, false), STORING, environment(root),
            themes, ClientCapabilities.none());

        assertThat(written(root)).anyMatch(name -> name.endsWith(STATE_FILE))
            .anyMatch(name -> name.contains("Repository"))
            .noneMatch(name -> name.endsWith(SCREENS_FILE))
            .noneMatch(name -> name.contains(NAVIGATION));
    }

    @Test
    void shouldNoteScreensOffWithoutTheComposeRenderer(@TempDir final Path root) {

        final FakeSourceEnvironment environment = environment(root);
        final FrontendViewModel htmxOnly = new FrontendViewModel(PATH, view().fields(), false,
            Set.of(FrontendViewModel.HTMX), false, FrontendViewShape.UNSTATED);

        ComposeFrontendEmitter.emit(metadata(false), htmxOnly, STORING, environment, new ComposeThemeEmitter(),
            ClientCapabilities.none());

        assertThat(environment.recorded().notes()).singleElement()
            .asString()
            .contains("screens = false")
            .contains("compose");
    }

    private static List<String> written(final Path root) throws IOException {

        try (Stream<Path> files = Files.walk(root)) {

            return files.filter(Files::isRegularFile).map(path -> path.getFileName().toString()).sorted().toList();
        }
    }

    private static FakeSourceEnvironment environment(final Path root) {

        return FakeSourceEnvironment.builder()
            .withOption(KmpOutput.OPTION, root.toString())
            .withType(FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of()))
            .build();
    }

    private static FrontendViewModel view() {

        return view(OfflineMode.NONE, true);
    }

    private static FrontendViewModel view(final OfflineMode offline, final boolean screens) {

        final FrontendFieldModel title = new FrontendFieldModel("title", "Title", ClassName.get(String.class), false,
            true, true, FieldSurface.of(FieldListing.NONE, FieldConstraints.none()));
        return new FrontendViewModel(PATH, List.of(title), false, Set.of(FrontendViewModel.COMPOSE),
            new ComposeOutput(offline, screens), FrontendViewShape.UNSTATED, List.of());
    }

    private static EntityMetadata metadata(final boolean screens) {

        final FrontendDirective frontend
            = FrontendDirective.of("", "SERVICE", List.of(), false, false).withScreens(screens);
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null,
            new ClientDirective(LOWER_NAME, "", false), frontend, null, null, null);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "TicketEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(LOWER_NAME, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
