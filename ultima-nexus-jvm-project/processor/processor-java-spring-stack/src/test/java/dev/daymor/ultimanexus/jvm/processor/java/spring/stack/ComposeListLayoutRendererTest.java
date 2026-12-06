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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the layout a generated list row is drawn in.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeListLayoutRendererTest {

    /** The route fixture. */
    private static final String PATH = "companies";

    /** The entity the rows belong to, from which each label's bundle key is derived. */
    private static final String ENTITY_NAME = "Company";

    /** A field name fixture. */
    private static final String NAME_FIELD = "name";

    /**
     * The columns the table layout joins on one line.
     *
     * <p>
     * Null-safe: a bare {@code toString()} on an unset optional column renders the four characters
     * {@code null} into the row a person reads.
     * </p>
     */
    private static final String COLUMNS = "(item.name ?: \"\")";

    /** The composable a table row opens with. */
    private static final String ROW_OPEN = "ListItem(";

    /** The composable a card row opens with. */
    private static final String CARD_OPEN = "ElevatedCard(";

    /** The gesture both layouts bind to open a record. */
    private static final String OPEN_GESTURE = "clickable { item.id?.let(onOpen) }";

    /** The Material import only the card layout needs. */
    private static final String CARD_IMPORT = "import androidx.compose.material3.ElevatedCard";

    /** The Material import only the table layout needs. */
    private static final String TABLE_IMPORT = "import androidx.compose.material3.ListItem";

    @Test
    void shouldDrawRowsOfColumnsWhenNoLayoutWasChosen() {

        final String row
            = new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.TABLE_LAYOUT)).row(() -> COLUMNS);

        assertThat(row).contains(ROW_OPEN)
            .as("the first declared column is the record's identity, so it is the headline")
            .contains("headlineContent = { Text(text = " + COLUMNS + ") }")
            .doesNotContain(CARD_OPEN);
    }

    @Test
    void shouldRenderAnAbsentColumnAsNothingRatherThanTheWordNull() {

        // Kotlin's toString() on a null reference produces the four characters "null", which is then
        // drawn for the person reading the list — every row of every entity with an unset optional
        // column read "null · 180" until the app was looked at rather than asserted on.
        final String row
            = new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.TABLE_LAYOUT)).row(() -> COLUMNS);

        assertThat(row).as("a bare toString() renders an unset column as the word null")
            .doesNotContain("item." + NAME_FIELD + ".toString()");
    }

    @Test
    void shouldDropBlankColumnRatherThanJoinItsSeparator() {

        // An empty column that still contributes its separator reads as " · 180", which looks like a
        // missing word rather than like a record with one fewer column. Two columns are needed for a
        // supporting line to be emitted at all.
        final ComposeListLayoutRenderer renderer
            = new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.TABLE_LAYOUT, NAME_FIELD, "duration"));
        final String row = renderer.row(() -> COLUMNS);

        assertThat(row).as("blank columns must be dropped before the separator is joined")
            .contains("filter { it.isNotBlank() }");
    }

    @Test
    void shouldDrawOneCardPerRecordWhenTheCardLayoutWasChosen() {

        final String row
            = new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.CARDS_LAYOUT)).row(() -> COLUMNS);

        assertThat(row).contains(CARD_OPEN).contains("Modifier.padding(16.dp)").doesNotContain(ROW_OPEN);
    }

    @Test
    void shouldLabelEachFieldWhenDrawnAsTheCard() {

        final String row
            = new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.CARDS_LAYOUT)).row(() -> COLUMNS);

        assertThat(row).as("a label and its value are separate lines, so they can be weighted apart")
            .contains("Text(text = uiText(\"ultima-nexus.field.company.name\", \"Name\"), "
                + "style = MaterialTheme.typography.labelSmall)")
            .contains("Text(text = (item.name ?: \"\"), style = MaterialTheme.typography.bodyLarge)");
    }

    @Test
    void shouldOpenTheRecordFromEitherLayout() {

        final ComposeListLayoutRenderer table
            = new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.TABLE_LAYOUT));
        final ComposeListLayoutRenderer cards
            = new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.CARDS_LAYOUT));

        assertThat(table.row(() -> COLUMNS)).contains(OPEN_GESTURE);
        assertThat(cards.row(() -> COLUMNS)).contains(OPEN_GESTURE);
    }

    @Test
    void shouldImportTheCardTypeOnlyWhenTheCardLayoutIsDrawn() {

        assertThat(new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.CARDS_LAYOUT)).imports())
            .contains(CARD_IMPORT)
            .doesNotContain(TABLE_IMPORT);
        assertThat(new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.TABLE_LAYOUT)).imports())
            .contains(TABLE_IMPORT)
            .doesNotContain(CARD_IMPORT);
    }

    @Test
    void shouldNameNoColourOrFontSoTheThemeStaysInCharge() {

        final String row
            = new ComposeListLayoutRenderer(ENTITY_NAME, view(FrontendViewShape.CARDS_LAYOUT)).row(() -> COLUMNS);

        assertThat(row).as("spacing is structure; colour and type size belong to the theme")
            .doesNotContain("Color(")
            .doesNotContain("fontSize")
            .doesNotContain(".sp)");
    }

    private static FrontendViewModel view(final String layout) {

        return view(layout, NAME_FIELD);
    }

    /**
     * A view over the named columns.
     *
     * @param  layout The layout the list is drawn as.
     * @param  fields The columns the view displays.
     * @return        The view.
     */
    private static FrontendViewModel view(final String layout, final String... fields) {

        final List<FrontendFieldModel> columns = new ArrayList<>(fields.length);

        for (final String field: fields) {

            columns.add(FrontendFieldModel.of(field, "Name", ClassName.get(String.class), false, true, true));
        }

        return new FrontendViewModel(PATH, columns, false, Set.of(FrontendViewModel.COMPOSE), false,
            new FrontendViewShape(List.of(), List.of(), List.of(), 0, List.of(), List.of(), layout));
    }
}
