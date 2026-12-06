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
 * Unit tests for how the generated multiplatform screens are laid out.
 *
 * <p>
 * Separate from the behavioural tests beside them because presentation is a
 * distinct concern and, unlike behaviour, it is only ever seen on a screen —
 * every defect these cover shipped green through a suite that asserted state.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeScreenLayoutTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Company";

    /** The REST and frontend route. */
    private static final String PATH = "companies";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The single editable field. */
    private static final String NAME_FIELD = "name";

    /** The label the single editable field carries. */
    private static final String NAME_LABEL = "Name";

    /** The list and the form, the two screens whose way back may be absent. */
    private static final int SCREENS_TAKING_A_NULLABLE_BACK = 2;

    /** The list, the detail and the form, each taking the bar as a slot the host may suppress. */
    private static final int SCREENS_TAKING_A_TOP_BAR = 3;

    /** The opt-in every function touching the experimental Material bar must carry. */
    private static final String OPT_IN = "@OptIn(ExperimentalMaterial3Api::class)";

    /** The navigation slot as the list and the form render it. */
    private static final String NULLABLE_BACK_SLOT = "navigationIcon = { BackAffordance(onBack) },";

    /** The import keyword, as it opens a line. */
    private static final String IMPORT_KEYWORD = "import ";

    /** An import at the start of its own line, which is the only place one may appear. */
    private static final String IMPORT_LINE = "\n" + IMPORT_KEYWORD;

    /** The store import the failed-sync banner needs. */
    private static final String SYNC_STATE_IMPORT = IMPORT_LINE + "dev.daymor.ultimanexus.kmp.store.SyncState";

    @Test
    void shouldFillTheWidthSoTheListIsNotPinnedToItsWidestControl() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        assertThat(source).as("a screen is a Scaffold so it has an app bar and fills the window")
            .contains("Scaffold(")
            .contains("modifier = modifier.fillMaxSize()")
            .contains("TopAppBar(")
            .doesNotContain("Column(modifier = modifier.padding(16.dp))");
    }

    @Test
    void shouldRenderTheFailedSyncSoAnUnreachableServerIsNotAnEmptyList() {

        final String source = new ComposeScreenGenerator(metadata(), offlineView(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("current.sync as? SyncState.Failed")
            .contains("state.sync()")
            .as("an indented import does not compile")
            .contains(SYNC_STATE_IMPORT)
            .contains(IMPORT_LINE + "androidx.compose.ui.Alignment");
    }

    @Test
    void shouldLeaveTheSyncBannerOutWhenTheScreenHasNoStoreToSyncWith() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        assertThat(source).doesNotContain("SyncState");
    }

    @Test
    void shouldLeaveNoGapAmongTheImportsWhenAnOptionalOneIsNotEmitted() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();
        final List<String> importLines = source.lines()
            .dropWhile(line -> !line.startsWith(IMPORT_KEYWORD))
            .takeWhile(line -> line.startsWith(IMPORT_KEYWORD) || line.isBlank())
            .toList();

        assertThat(importLines.subList(0, importLines.size() - 1))
            .as("an omitted optional import must not leave a gap behind")
            .noneMatch(String::isBlank);
    }

    @Test
    void shouldTitleTheScreenWithTheSameLabelTheOtherRenderersUse() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("title = uiText(\"ultima-nexus.entity.company\", \"Companies\")");
    }

    @Test
    void shouldNameNoLibraryBeyondTheOneEveryConsumerAlreadyHas() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        // `UiIcons` is the framework's own and travels with the runtime the generated screen already
        // imports, so it is deliberately NOT what this guards against. The bar is the separate
        // material-icons artifact, which a consumer would have to add before the generated code
        // compiled at all.
        assertThat(source).as("material-icons is a separate artifact; a few glyphs do not justify requiring it")
            .doesNotContain("androidx.compose.material.icons")
            .doesNotContain("Icons.Filled")
            .doesNotContain("Icons.AutoMirrored")
            .doesNotContain("Icons.Default");
    }

    @Test
    void shouldResolveEveryFixedWordThroughTheCatalogueSoScreensCanBeTranslated() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        assertThat(source).as("a hardcoded literal cannot be translated, however complete the bundle is")
            .contains("uiText(UiText.NEW)")
            .contains("uiText(UiText.BACK)")
            .contains("uiText(UiText.EDIT)")
            .contains("uiText(UiText.DELETE)")
            .doesNotContain("Text(text = \"New\")")
            .doesNotContain("Text(text = \"Back\")")
            .doesNotContain("Text(text = \"Edit\")")
            .doesNotContain("Text(text = \"Delete\")");

        // The retry affordance rides on the offline sync banner, so it only exists on that view.
        final String offline
            = new ComposeScreenGenerator(metadata(), offlineView(), StoreFileConfigs.none()).generate();

        assertThat(offline).contains("uiText(UiText.TRY_AGAIN)").doesNotContain("Text(text = \"Retry\")");
    }

    @Test
    void shouldGiveTheDetailScreenTheNavigationIconRatherThanTextButton() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        // Material puts an icon button in the navigation slot; a text button there reads as an action
        // rather than as the way back, which is what left listeners unable to leave the screen.
        assertThat(source).contains("onBack = { state.clearSelection(); onBack() },")
            .contains(NULLABLE_BACK_SLOT)
            .contains("imageVector = UiIcons.ArrowBack")
            .contains("contentDescription = uiText(UiText.BACK)");
    }

    @Test
    void shouldLetTheHostSuppressTheScreensOwnTopBar() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        // Nested under an application's own scaffold the screen would otherwise show a second bar
        // below the host's. A null slot renders none; the default keeps a standalone screen unchanged.
        assertThat(source).as("every screen takes the bar as a nullable slot")
            .contains("topBar: (@Composable () -> Unit)? = {")
            .contains("topBar = { topBar?.invoke() },")
            .as("the bar itself is shared so the three screens cannot drift")
            .contains("private fun ScreenTopBar(title: String, onBack: (() -> Unit)?)");
        assertThat(source.split("topBar = \\{ topBar\\?\\.invoke\\(\\) \\},")).as("all three screens use the slot")
            .hasSize(SCREENS_TAKING_A_TOP_BAR + 1);
        assertThat(source.split("TopAppBar\\(")).as("the bar is emitted once, inside the shared helper").hasSize(2);

        // TopAppBar is an experimental Material API and a screen's own @OptIn does not reach a sibling
        // function, so the shared helper needs one of its own or the generated file does not compile.
        assertThat(source).as("the shared bar carries its own opt-in")
            .contains(OPT_IN + "\n@Composable\nprivate fun ScreenTopBar(");
    }

    @Test
    void shouldGiveEveryReachableScreenItsOwnWayBack() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        // A list or a form reached from a hub is as much a destination as a detail screen, and on a
        // platform with no system Back a screen without a way out is a one-way door.
        assertThat(source).as("the list screen takes and renders a way back")
            .contains("onBack: (() -> Unit)? = null,")
            .contains(NULLABLE_BACK_SLOT);
        assertThat(source.split("onBack: \\(\\(\\) -> Unit\\)\\? = null,"))
            .as("both the list and the form take a way back that may be absent")
            .hasSize(SCREENS_TAKING_A_NULLABLE_BACK + 1);
    }

    @Test
    void shouldRenderNoBackControlWhenTheScreenIsTheHostsStartDestination() {

        final String source = new ComposeScreenGenerator(metadata(), onlineView(), StoreFileConfigs.none()).generate();

        // An arrow that does nothing is worse than no arrow: a screen with nowhere to go back to
        // must render no control rather than a dead one.
        assertThat(source).contains("private fun BackAffordance(onBack: (() -> Unit)?)")
            .contains("if (onBack != null)");
    }

    private static FrontendViewModel offlineView() {

        return view(true);
    }

    private static FrontendViewModel onlineView() {

        return view(false);
    }

    private static FrontendViewModel view(final boolean offline) {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of(NAME_FIELD, NAME_LABEL, ClassName.get(String.class), false, true, true)),
            false, Set.of(FrontendViewModel.COMPOSE), offline);
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
