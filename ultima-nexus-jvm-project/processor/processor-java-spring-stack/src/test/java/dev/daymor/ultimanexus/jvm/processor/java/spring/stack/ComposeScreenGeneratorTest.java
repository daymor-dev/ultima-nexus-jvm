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
import java.util.regex.Pattern;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generated multiplatform screens and navigation graph.
 *
 * <p>
 * These assert the rendered text. That the rendered text also compiles and
 * behaves is proven separately, by the checked-in copy of real output the
 * multiplatform frontend runtime compiles and runs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeScreenGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Company";

    /** The REST and frontend route. */
    private static final String PATH = "companies";

    /** The generated entity simple name. */
    private static final String ENTITY_CLASS = "CompanyEntity";

    /** The table name. */
    private static final String TABLE_NAME = "company";

    /** The discriminator column. */
    private static final String DISCRIMINATOR = "dtype";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The single editable field. */
    private static final String NAME_FIELD = "name";

    /** The edit callback the gated screens must not offer. */
    private static final String ON_EDIT = "onEdit";

    /** The generated multiplatform frontend subpackage. */
    private static final String COMPOSE_PACKAGE = ".frontend.compose";

    /** The subpackage the always-regenerated default screens land in. */
    private static final String GENERATED_PACKAGE = ".generated";

    /** The import keyword, as it opens a line. */
    private static final String IMPORT_KEYWORD = "import ";

    /** The label the single editable field carries. */
    private static final String NAME_LABEL = "Name";

    /** The form screen's record identity, present only when the entity exposes an update. */
    private static final String FORM_ID_PARAMETER = "id: String? = null";

    @Test
    void shouldEmitTheDefaultScreenBelowTheScreensTheApplicationCalls() {

        final ComposeScreenGenerator generator
            = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none());

        assertThat(generator.packageName()).isEqualTo(PACKAGE_NAME + COMPOSE_PACKAGE + GENERATED_PACKAGE);
        assertThat(generator.fileName()).isEqualTo("DefaultCompanyScreens.kt");
    }

    @Test
    void shouldImportTheStateHolderIntoTheDefaultScreensPackage() {

        final String source = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("the defaults now sit a package below the holder, so it has to be imported")
            .contains(IMPORT_KEYWORD + PACKAGE_NAME + COMPOSE_PACKAGE + ".CompanyScreenState");
    }

    @Test
    void shouldRenderEveryLoadOutcomeSoNoBranchIsSilentlyDropped() {

        final String source = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("is LoadState.Loading ->")
            .contains("is LoadState.Failed ->")
            .contains("is LoadState.Idle ->");
    }

    @Test
    void shouldKeepTheScreenFreeOfTransportConcerns() {

        final String source = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("the screen reads the holder and calls back into it, and reaches no client")
            .doesNotContain("KmpClientTransport")
            .doesNotContain("KmpClientRequest");
    }

    @Test
    void shouldWireTheFormBackIntoTheHoldersIntents() {

        final String source = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("onValueChange = { state.editName(it) }");
    }

    @Test
    void shouldNavigateOnlyThroughSubmitSoAnInvalidFormIsNeverAbandoned() {

        final String source = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("invoking onDone beside submit pops the screen even when nothing was saved")
            .contains("state.submit { onDone() }")
            .doesNotContain("state.submit(); onDone()");
    }

    @Test
    void shouldOfferEditAndDeleteOnTheDetailScreen() {

        final String source = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("onEdit: (String) -> Unit = {}")
            .contains("onClick = { onEdit(id) }")
            .contains("state.delete(id)");
    }

    @Test
    void shouldSeedTheFormFromTheRecordNamedByItsRoute() {

        final String source = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains(FORM_ID_PARAMETER).contains("LaunchedEffect(id) { id?.let(state::edit) }");
    }

    @Test
    void shouldOfferNoEditOrDeleteWhenTheEntityDoesNotExposeThem() {

        final String source
            = new ComposeScreenGenerator(readOnlyWriteMetadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("a button whose intent does not exist would not compile")
            .doesNotContain(ON_EDIT)
            .doesNotContain("state.delete")
            .doesNotContain("state::edit");
    }

    @Test
    void shouldGenerateDestinationsPerEntitySoTwoEntitiesCanShareOneGraph() {

        final String source = new ComposeNavigationGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(source).as("type-safe routing keys a destination by its type, so it cannot be shared")
            .contains("public object CompanyRoutes")
            .contains("public data object List : EntityDestination")
            .contains("public data class Detail(val id: String) : EntityDestination");
    }

    @Test
    void shouldLetTheFormRouteNameTheRecordSoEditingIsExpressible() {

        final String source = new ComposeNavigationGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(source).as("a Form object cannot say WHICH record to edit")
            .contains("public data class Form(val " + FORM_ID_PARAMETER + ") : EntityDestination")
            .contains("onEdit = { editedId -> navController.navigate(CompanyRoutes.Form(editedId)) }")
            .contains("id = entry.toRoute<CompanyRoutes.Form>().id");
    }

    @Test
    void shouldKeepTheCreateOnlyFormRouteWhenTheEntityExposesNoUpdate() {

        final String source
            = new ComposeNavigationGenerator(readOnlyWriteMetadata(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("public data object Form : EntityDestination")
            .doesNotContain(ON_EDIT)
            .contains("navController.navigate(CompanyRoutes.Form) }");
    }

    @Test
    void shouldMountTheScreensAsGraphTheApplicationComposes() {

        final String source = new ComposeNavigationGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(source).as("the application owns the host and the start destination, not the generator")
            .contains("public fun NavGraphBuilder.CompanyGraph(")
            .doesNotContain("NavHost(");
    }

    @Test
    void shouldRenderBooleansAsCheckboxRatherThanText() {

        final String source = new ComposeScreenGenerator(metadata(), booleanView(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("checked = form.active,").doesNotContain("value = form.active");
    }

    @Test
    void shouldShowPointingHandOverEveryClickable() {

        // Arrange — the web and desktop targets draw their own controls, so nothing inherits a hand cursor.
        final String source = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        // Act
        final long clickables = Pattern
            .compile("(?<![\\w.])(TextButton|IconButton|Button|DropdownMenuItem|"
                + "FilterChip|Checkbox|ExtendedFloatingActionButton)\\(|\\.clickable[ (]")
            .matcher(source)
            .results()
            .count();
        final long cursors = Pattern.compile("pointerCursor\\(").matcher(source).results().count();

        // Assert
        assertThat(clickables).as("the screens render something clickable").isPositive();
        assertThat(cursors).as("a clickable without the pointing hand").isEqualTo(clickables);
    }

    private static FrontendViewModel booleanView() {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of("active", "Active", TypeName.BOOLEAN, false, true, false)), false,
            Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of(NAME_FIELD, NAME_LABEL, ClassName.get(String.class), false, true, true)),
            false, Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static EntityMetadata metadata() {

        return metadata(CrudOperationSet.all());
    }

    private static EntityMetadata metadata(final CrudOperationSet operations) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(operations, PATH)
            .persistence(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static EntityMetadata readOnlyWriteMetadata() {

        return metadata(CrudOperationSet.of("SAVE", "FIND_BY_ID", "FIND_ALL"));
    }
}
