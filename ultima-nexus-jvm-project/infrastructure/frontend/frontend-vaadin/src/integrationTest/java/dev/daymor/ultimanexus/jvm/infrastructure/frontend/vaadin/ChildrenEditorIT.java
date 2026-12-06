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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.textfield.TextField;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendChildrenAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildField;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildRow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests proving the Vaadin form edits the ordered children of the record in place, in a real UI session:
 * what the rows start as, how a row is added, edited, moved and removed on screen without storing anything, and what
 * one save stores.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenEditorIT extends BrowserlessTest {

    /** The collection the editor edits. */
    private static final String BOOKS = "books";

    /** The first book. */
    private static final String DUNE = "Dune";

    /** The second book. */
    private static final String EMMA = "Emma";

    /** The book added. */
    private static final String PERSUASION = "Persuasion";

    /** The second book once edited. */
    private static final String ANNOTATED = "Emma, annotated";

    /** The control moving a row down. */
    private static final String DOWN = "down";

    /** The input every row carries. */
    private static final String TITLE = "title";

    /** Reads and stores the shelf's books, read afresh by every case. */
    private static final Books ACCESSOR = new Books();

    /** The parent being edited. */
    private static final String SHELF_ID = "7";

    @BeforeEach
    void resetTheStore() {

        ACCESSOR.reset();
    }

    @Test
    void shouldHideTheEditorWhileRecordIsCreated() {

        final Shelf shelf = show(null);

        assertThat(shelf.editor.isVisible()).isFalse();
        assertThat(titles()).isEmpty();
    }

    @Test
    void shouldShowAnInputPerFieldOfEveryStoredChildInItsOrder() {

        show(SHELF_ID);

        assertThat(titleInput(0).getValue()).isEqualTo(DUNE);
        assertThat(titleInput(1).getValue()).isEqualTo(EMMA);
        assertThat(titles()).hasSize(2);
    }

    @Test
    void shouldAddEditMoveAndRemoveRowsOnScreenWithoutStoringAnything() {

        show(SHELF_ID);

        click(ChildrenEditor.addId(BOOKS));
        test(titleInput(2)).setValue(PERSUASION);
        click(ChildrenEditor.rowControlId(BOOKS, 0, DOWN));

        assertThat(titles()).containsExactly(EMMA, DUNE, PERSUASION);

        click(ChildrenEditor.rowControlId(BOOKS, 1, "remove"));

        assertThat(titles()).containsExactly(EMMA, PERSUASION);
        assertThat(ACCESSOR.replaced).isEmpty();
    }

    @Test
    void shouldNotOfferMovingTheFirstRowUpOrTheLastRowDown() {

        show(SHELF_ID);

        assertThat(find(Button.class).id(ChildrenEditor.rowControlId(BOOKS, 0, "up")).isEnabled()).isFalse();
        assertThat(find(Button.class).id(ChildrenEditor.rowControlId(BOOKS, 1, DOWN)).isEnabled()).isFalse();
        assertThat(find(Button.class).id(ChildrenEditor.rowControlId(BOOKS, 0, DOWN)).isEnabled()).isTrue();
    }

    @Test
    void shouldStoreTheWholeListInTheOrderShownWhenSaved() {

        show(SHELF_ID);
        click(ChildrenEditor.rowControlId(BOOKS, 1, "up"));
        test(titleInput(0)).setValue(ANNOTATED);
        click(ChildrenEditor.addId(BOOKS));
        test(titleInput(2)).setValue(PERSUASION);

        click(ChildrenEditor.saveId(BOOKS));

        assertThat(ACCESSOR.replaced).singleElement().satisfies(rows -> {

            assertThat(rows).extracting(UiChildRow::id).containsExactly("b", "a", null);
            assertThat(rows).extracting(row -> row.text(TITLE)).containsExactly(ANNOTATED, DUNE, PERSUASION);
        });
        assertThat(titles()).as("the rows are read back from the store").containsExactly(ANNOTATED, DUNE, PERSUASION);
    }

    @Test
    void shouldKeepWhatWasEditedOnScreenAndStoreNothingWhenTheAccessorRefusesTheList() {

        show(SHELF_ID);
        ACCESSOR.refuseWith(new Refusal());
        test(titleInput(0)).setValue(ANNOTATED);

        assertThatThrownBy(() -> click(ChildrenEditor.saveId(BOOKS))).isInstanceOf(Refusal.class);

        assertThat(ACCESSOR.replaced).as("a refused list stores nothing").isEmpty();
        assertThat(titles()).as("the person's edits stay on screen to be corrected").containsExactly(ANNOTATED, EMMA);
    }

    // Resolved afresh each time: every action draws the rows again.
    private void click(final String id) {

        test(find(Button.class).id(id)).click();
    }

    private Shelf show(final @Nullable String id) {

        final Shelf shelf = new Shelf();
        UI.getCurrent().add(shelf);
        shelf.setParameter(null, id);
        shelf.editor.showFor(shelf.editedId());
        return shelf;
    }

    private TextField titleInput(final int index) {

        return find(TextField.class).id(ChildrenEditor.inputId(BOOKS, index, TITLE));
    }

    private List<String> titles() {

        return find(TextField.class).all()
            .stream()
            .filter(field -> field.getId().filter(id -> id.startsWith(ChildrenEditor.ID_PREFIX)).isPresent())
            .map(TextField::getValue)
            .toList();
    }

    /** Stores the lists it is given and answers them back, as the generated accessor does. */
    private static final class Books implements FrontendChildrenAccessor<String> {

        /** The children as stored. */
        private List<UiChildRow> stored = List.of();

        /** The refusal the next replace raises; empty when it stores. */
        private final List<Refusal> refusals = new ArrayList<>();

        /** Every list stored. */
        private final List<List<UiChildRow>> replaced = new ArrayList<>();

        private static UiChildRow storedAs(final UiChildRow row) {

            String id = row.id();

            if (id == null) {

                id = "new-" + row.text(TITLE);
            }
            return new UiChildRow(id, row.values());
        }

        private void refuseWith(final Refusal refused) {

            refusals.add(refused);
        }

        private void reset() {

            refusals.clear();
            stored = List.of(new UiChildRow("a", Map.of(TITLE, DUNE)), new UiChildRow("b", Map.of(TITLE, EMMA)));
            replaced.clear();
        }

        @Override
        public String name() {

            return BOOKS;
        }

        @Override
        public String label() {

            return "Books";
        }

        @Override
        public List<UiChildField> fields() {

            return List.of(new UiChildField(TITLE, "Title", true));
        }

        @Override
        public List<UiChildRow> rows(final String parentId) {

            return List.copyOf(stored);
        }

        @Override
        public void replace(final String parentId, final List<UiChildRow> rows) {

            if (!refusals.isEmpty()) {

                throw refusals.getFirst();
            }
            replaced.add(rows);
            stored = rows.stream().map(Books::storedAs).toList();
        }
    }

    /** What an accessor raises when the caller's roles do not admit the children. */
    private static final class Refusal extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        Refusal() {

            super("The caller may not change these children.");
        }
    }

    /**
     * A shelf as its form edits it.
     *
     * @param name the shelf's name.
     */
    private record ShelfRow(String name) {}

    /** A shelf's form, with the editor below it. */
    private static final class Shelf extends AbstractEntityFormView<ShelfRow> {

        @Serial
        private static final long serialVersionUID = 1L;

        /** The editor under test. */
        private final ChildrenEditor<String> editor;

        Shelf() {

            super(List.of(new FrontendFormField<>("name", "Name", true, ShelfRow::name)), values -> {

                // Creating a shelf is out of scope here.
            }, (id, values) -> {

                // Updating a shelf is out of scope here.
            }, id -> new ShelfRow("Reference"), () -> {

                // Cancelling navigates nowhere in these cases.
            });
            this.editor = new ChildrenEditor<>("Shelf", ACCESSOR, id -> id);
            add(editor);
        }
    }
}
