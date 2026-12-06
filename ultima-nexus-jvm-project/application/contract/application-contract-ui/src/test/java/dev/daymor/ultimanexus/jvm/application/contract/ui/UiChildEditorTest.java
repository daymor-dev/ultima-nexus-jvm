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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UiChildEditor}, the whole editor a client reads and the accessor's default way of building it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiChildEditorTest {

    /** The collection. */
    private static final String BOOKS = "books";

    /** The collection's heading. */
    private static final String BOOKS_LABEL = "Books";

    /** The input's label. */
    private static final String TITLE_LABEL = "Title";

    /** The first book. */
    private static final String DUNE = "Dune";

    /** The second book. */
    private static final String EMMA = "Emma";

    /** Another parent. */
    private static final String OTHER_SHELF = "shelf-2";

    /** The one input of a row. */
    private static final String TITLE = "title";

    /** The parent whose children the accessor holds. */
    private static final String SHELF = "shelf-1";

    @Test
    void shouldCarryTheCollectionItsInputsAndItsRowsInOrder() {

        final Accessor accessor = new Accessor();

        final UiChildEditor editor = accessor.editor(SHELF);

        assertThat(editor.name()).isEqualTo(BOOKS);
        assertThat(editor.label()).isEqualTo(BOOKS_LABEL);
        assertThat(editor.fields()).containsExactly(new UiChildField(TITLE, TITLE_LABEL, true));
        assertThat(editor.rows()).extracting(row -> row.text(TITLE)).containsExactly(DUNE, EMMA);
    }

    @Test
    void shouldReadTheRowsOfTheParentItIsAskedFor() {

        final Accessor accessor = new Accessor();

        accessor.editor(OTHER_SHELF);

        assertThat(accessor.read).containsExactly(OTHER_SHELF);
    }

    @Test
    void shouldCopyItsListsSoTheEditorCannotChangeAfterwards() {

        final List<UiChildRow> rows = new ArrayList<>(List.of(UiChildRow.added(Map.of(TITLE, DUNE))));
        final UiChildEditor editor = new UiChildEditor(BOOKS, BOOKS_LABEL, List.of(), rows);

        rows.clear();

        assertThat(editor.rows()).hasSize(1);
    }

    private static final class Accessor implements FrontendChildrenAccessor<String> {

        /** The parents the rows were read for, and the replaces, in call order. */
        private final List<String> read = new ArrayList<>();

        @Override
        public String name() {

            return BOOKS;
        }

        @Override
        public String label() {

            return BOOKS_LABEL;
        }

        @Override
        public List<UiChildField> fields() {

            return List.of(new UiChildField(TITLE, TITLE_LABEL, true));
        }

        @Override
        public List<UiChildRow> rows(final String parentId) {

            read.add(parentId);
            return List.of(new UiChildRow("a", Map.of(TITLE, DUNE)), new UiChildRow("b", Map.of(TITLE, EMMA)));
        }

        @Override
        public void replace(final String parentId, final List<UiChildRow> rows) {

            read.add("replace " + parentId);
        }
    }
}
