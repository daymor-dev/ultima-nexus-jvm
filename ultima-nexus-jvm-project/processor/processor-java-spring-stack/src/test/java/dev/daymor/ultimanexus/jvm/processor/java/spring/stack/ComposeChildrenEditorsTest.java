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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for what an ordered-children editor adds to the generated Compose state holder and form screen of its
 * parent.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeChildrenEditorsTest {

    /** The call storing the list through the client. */
    private static final String REPLACE_CALL = "client.replaceBooksEditor(id, editor.rows)";

    /** The editor on the form. */
    private static final String SECTION = "ChildrenEditorSection(";

    @Test
    void shouldHoldTheWorkingListInThePresentationState() {

        final String state = state(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(state).contains("    val booksEditor: ChildrenEditorModel = ChildrenEditorModel(),")
            .contains("import dev.daymor.ultimanexus.kmp.frontend.ChildrenEditorModel");
    }

    @Test
    void shouldReadTheEditorThroughTheClientAndReportFailureAsState() {

        final String state = state(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(state).contains("public fun loadBooksEditor(id: String) {")
            .contains("val editor = client.readBooksEditor(id)")
            .contains("it.booksEditor.failed(failure.toLoadState())");
    }

    @Test
    void shouldChangeTheListOnlyInStateUntilSaved() {

        final String state = state(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(state).contains("public fun addBooksRow() {")
            .contains("public fun moveBooksRow(index: Int, step: Int) {")
            .contains("public fun removeBooksRow(index: Int) {")
            .contains("public fun editBooksCell(index: Int, name: String, text: String) {")
            .contains("it.booksEditor.added()")
            .contains("it.booksEditor.moved(index, step)")
            .contains("it.booksEditor.removed(index)")
            .contains("it.booksEditor.edited(index, name, text)");
    }

    @Test
    void shouldStoreTheWholeListAtOnceAndShowWhatTheServerKept() {

        final String state = state(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(state).contains("public fun saveBooksEditor(id: String) {")
            .contains("if (!editor.canSave()) {")
            .contains(REPLACE_CALL)
            .contains("replacedBy(answer, stored = true)");
    }

    @Test
    void shouldAddNothingToAnEntityWithoutAnEditor() {

        final String state = state(ChildrenEditorFixtures.shelfWithoutEditor());

        assertThat(state).doesNotContain("Editor").doesNotContain("ChildrenEditorModel");
        assertThat(screens(ChildrenEditorFixtures.shelfWithoutEditor())).doesNotContain("ChildrenEditorSection");
    }

    @Test
    void shouldMountTheEditorOnTheFormOfStoredParentOnly() {

        final String screens = screens(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(screens).contains("import dev.daymor.ultimanexus.kmp.frontend.ChildrenEditorSection")
            .contains("LaunchedEffect(id) { id?.let { state.loadBooksEditor(it) } }")
            .contains("if (id != null) {\n            ChildrenEditorSection(")
            .contains("model = current.booksEditor,")
            .contains("onAdd = state::addBooksRow,")
            .contains("onMove = state::moveBooksRow,")
            .contains("onRemove = state::removeBooksRow,")
            .contains("onEdit = state::editBooksCell,")
            .contains("onSave = { state.saveBooksEditor(id) },")
            .contains("onRetry = { state.loadBooksEditor(id) },");
    }

    @Test
    void shouldHeadTheEditorWithTheCollectionsTranslatedLabel() {

        assertThat(screens(ChildrenEditorFixtures.shelfWithEditor()))
            .contains("heading = uiText(\"ultima-nexus.field.shelf.books\", \"Books\"),");
    }

    @Test
    void shouldPlaceTheEditorInsideTheFormScreenNotTheOtherScreens() {

        final String screens = screens(ChildrenEditorFixtures.shelfWithEditor());
        final int form = screens.indexOf("public fun DefaultShelfFormScreen(");

        assertThat(screens.indexOf(SECTION)).isGreaterThan(form);
        assertThat(screens.indexOf(SECTION)).isEqualTo(screens.lastIndexOf(SECTION));
    }

    // The local store holds the parent's rows and not its children, so an offline holder reaches the children through
    // the client like an attachment, and takes it for that.
    @Test
    void shouldTakeTheClientAndNameItsExceptionOnAnOfflineHolderWithAnEditor() {

        final String state
            = new ComposeStateGenerator(ChildrenEditorFixtures.shelfWithEditor(), view(true), StoreFileConfigs.none())
                .generate();

        assertThat(state).contains("private val client: com.example.library.client.kmp.ShelfClient,")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpClientException")
            .contains("client.readBooksEditor(id)")
            .contains(REPLACE_CALL);
    }

    private static String state(final EntityMetadata metadata) {

        return new ComposeStateGenerator(metadata, view(), StoreFileConfigs.none()).generate();
    }

    private static String screens(final EntityMetadata metadata) {

        return new ComposeScreenGenerator(metadata, view(), StoreFileConfigs.none()).generate();
    }

    private static FrontendViewModel view() {

        return view(false);
    }

    private static FrontendViewModel view(final boolean offline) {

        return FrontendViewModel.of("shelves",
            List.of(FrontendFieldModel.of("title", "Title", ClassName.get(String.class), false, true, true)), false,
            Set.of(FrontendViewModel.COMPOSE), offline);
    }
}
