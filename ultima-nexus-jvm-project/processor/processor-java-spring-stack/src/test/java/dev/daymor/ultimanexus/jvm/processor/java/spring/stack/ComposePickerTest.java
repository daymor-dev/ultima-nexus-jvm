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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FieldLink;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldListing;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldSurface;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the relationship picker a generated Compose form renders.
 *
 * <p>
 * A to-one relationship was previously dropped before it reached any Compose surface, so the form
 * offered no way to file a record under its parent. These assert that it now becomes a picker rather
 * than a text field: a text field would compile, render, and submit whatever was typed as the
 * relationship.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposePickerTest {

    /** The package the fixture entity lives in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The fixture entity's simple name. */
    private static final String ENTITY_NAME = "Ticket";

    /** The fixture entity's REST path. */
    private static final String PATH = "/tickets";

    /** The relationship field under test. */
    private static final String TEAM_FIELD = "team";

    /** The target entity a picker chooses from. */
    private static final String TARGET_NAME = "Team";

    /** The plain text field beside it, so the two controls can be told apart. */
    private static final String TITLE_FIELD = "title";

    /** The inheritance discriminator the builder requires but the fixture does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The fixture entity's id type. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    /** The loader function the picker's state holder exposes. */
    private static final String LOAD_OPTIONS_FUNCTION = "public fun loadTeamOptions()";

    /** The runtime loader the state holder delegates the options load to. */
    private static final String OPTIONS_LOADER_PROPERTY
        = "private val teamOptionsLoader = PickerOptionsLoader(teamOptionsSource, scope)";

    /** Why a file without a picker must not name any picker artefact. */
    private static final String UNUSED_IMPORT_REASON = "an unused import fails a -Werror Kotlin build";

    @Test
    void shouldResolveTheToOneRelationshipToThePickerKind() {

        // Act
        final ComposeFieldKind kind = ComposeFieldKind.of(teamField());

        // Assert
        assertThat(kind).as("a relationship rendered as a text field submits whatever was typed")
            .isEqualTo(ComposeFieldKind.PICKER);
    }

    @Test
    void shouldSubmitTheChosenIdAsReferenceRatherThanText() {

        // Act
        final String state = new ComposeFormStateGenerator(metadata(), view()).generate();

        // Assert
        assertThat(state).as("the wire shape is a reference holding the id, not a bare string")
            .contains("public val teamValue: KmpReference? get() = team.ifBlank { null }?.let { KmpReference(it) }");
    }

    @Test
    void shouldSeedTheFormFromTheReferencesIdWhenEditing() {

        // Act
        final String state = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(state).as("editing reads the reference's id, not the related object")
            .contains("team = item.team?.id.orEmpty()");
    }

    @Test
    void shouldExposeTheOptionsFlowAndItsLoader() {

        // Act
        final String state = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(state).as("the options are supplied by the caller, because only it knows what reads as a name")
            .contains("private val teamOptionsSource: suspend () -> List<PickerOption> = { emptyList() }")
            .contains("public val teamOptions: StateFlow<PickerOptions> = teamOptionsLoader.state")
            .contains(LOAD_OPTIONS_FUNCTION);
    }

    @Test
    void shouldLoadTheOptionsThroughTheRuntimeLoaderSoFailuresBecomeState() {

        // Act
        final String state = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(state).as("a source launched bare lets a failure escape and cancel the holder's scope")
            .contains(OPTIONS_LOADER_PROPERTY)
            .contains("teamOptionsLoader.load()")
            .doesNotContain("scope.launch { mutableTeamOptions");
        assertThat(state).as("each runtime type the picker names is imported, and only once")
            .containsOnlyOnce("import dev.daymor.ultimanexus.kmp.frontend.PickerOptionsLoader\n")
            .containsOnlyOnce("import dev.daymor.ultimanexus.kmp.frontend.PickerOptions\n");
    }

    @Test
    void shouldLoadTheOptionsWhenTheFormEntersComposition() {

        // Act
        final String screens = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(screens).as("a form that never asks for its options renders an empty dropdown")
            .contains("LaunchedEffect(state) { state.loadTeamOptions() }");
    }

    @Test
    void shouldShowTheOptionsLoadAndOfferRetryWhenItFailed() {

        // Act
        final String screens = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(screens).as("a failed load must not read as a library with no records")
            .contains("when (val load = teamOptions.load) {")
            .contains("is LoadState.Loading -> LinearProgressIndicator(")
            .contains("text = load.message(),")
            .contains("if (load.failure.retryable) {")
            .contains("onClick = { state.loadTeamOptions() },")
            .contains("import androidx.compose.material3.LinearProgressIndicator\n");
    }

    @Test
    void shouldExposeTheOptionsLoaderOnTheOfflineHolderToo() {

        // Act
        final String state = new ComposeStateGenerator(metadata(), offlineView(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(state).as("an offline form offers the same relationship picker as an online one")
            .contains(OPTIONS_LOADER_PROPERTY)
            .contains(LOAD_OPTIONS_FUNCTION);
    }

    @Test
    void shouldRenderTheDropdownForThePickerAndTextForTheRest() {

        // Act
        final String screens = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(screens).as("the relationship gets a dropdown over the records that exist")
            .contains("ExposedDropdownMenuBox(")
            .contains("state.editTeam(option.id)");
        assertThat(screens).as("the plain field keeps its text input, so the picker did not replace every control")
            .contains("value = form.title");
    }

    @Test
    void shouldImportTheMenuExtensionBecauseTheScopeMemberIsHidden() {

        // Act
        final String screens = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Assert
        // Material 3 1.5 (Compose Multiplatform 1.13) hides the ExposedDropdownMenu member of the box scope and
        // offers the top-level extension of the same name: called without this import the generated file fails with
        // "Unresolved reference 'ExposedDropdownMenu'".
        assertThat(screens).as("the extension the picker's menu resolves to is imported by name")
            .contains("import androidx.compose.material3.ExposedDropdownMenu\n");
    }

    @Test
    void shouldNameTheLambdaParameterSoItIsNotShadowedByTheValueCallback() {

        // Act
        final String screens = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Assert
        // The implicit `it` inside the picker resolves to the surrounding onValueChange parameter,
        // which is the typed text rather than an option, and the generated file does not compile.
        assertThat(screens).as("the option lambda must name its parameter")
            .contains("firstOrNull { option -> option.id == form.team }");
    }

    @Test
    void shouldEmitNoPickerArtefactsWithoutRelationship() {

        // Act
        final String state = new ComposeStateGenerator(metadata(), textOnlyView(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(state).as(UNUSED_IMPORT_REASON).doesNotContain("PickerOption").doesNotContain("KmpReference");
    }

    @Test
    void shouldEmitNoOptionsLoadWithoutRelationship() {

        // Act
        final String screens
            = new ComposeScreenGenerator(metadata(), textOnlyView(), StoreFileConfigs.none()).generate();

        // Assert
        assertThat(screens).as(UNUSED_IMPORT_REASON)
            .doesNotContain("LinearProgressIndicator")
            .doesNotContain("LaunchedEffect(state)");
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH, List.of(titleField(), teamField()), false, Set.of(FrontendViewModel.COMPOSE),
            false);
    }

    private static FrontendViewModel offlineView() {

        return FrontendViewModel.of(PATH, List.of(titleField(), teamField()), false, Set.of(FrontendViewModel.COMPOSE),
            true);
    }

    private static FrontendViewModel textOnlyView() {

        return FrontendViewModel.of(PATH, List.of(titleField()), false, Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static FrontendFieldModel titleField() {

        return new FrontendFieldModel(TITLE_FIELD, "Title", ClassName.get(String.class), false, true, true,
            FieldSurface.of(FieldListing.NONE, FieldConstraints.none()));
    }

    private static FrontendFieldModel teamField() {

        return new FrontendFieldModel(TEAM_FIELD, TARGET_NAME, ClassName.get(PACKAGE_NAME, TARGET_NAME), false, true,
            false, new FieldSurface(FieldListing.NONE, FieldConstraints.none(),
                new FieldLink(FieldLink.LinkKind.TO_ONE, TARGET_NAME, "teams")));
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "TicketEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
