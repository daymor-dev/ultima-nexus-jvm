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
import java.util.Objects;
import java.util.function.Supplier;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;

/**
 * Draws a generated list row in the layout the entity chose.
 *
 * <p>
 * The layouts render the same columns from the same view model and differ only
 * in structure — a row of values against a stacked, labelled card. Keeping them
 * behind one seam is what makes the choice a declaration rather than a fork:
 * adding a layout means adding a case here, not a second list screen.
 * </p>
 *
 * <p>
 * Neither layout names a colour, a font, or a spacing scale. Those come from
 * the surrounding theme, which is what lets a brand change and a layout change
 * stay independent of each other.
 * </p>
 *
 * {@snippet :
 *
 * ComposeListLayoutRenderer layout = new ComposeListLayoutRenderer(view);
 *
 * String row = layout.row(this::columns);
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeScreenGenerator
 * @since  0.9.0
 */
final class ComposeListLayoutRenderer {

    /** The column a list row's body is emitted at, inside the items lambda. */
    private static final int ROW_INDENT = 20;

    /** One row per record, its column values joined on a single line. */
    private static final String TABLE_ROW_TEMPLATE
        = """
          ListItem(
              modifier = Modifier.pointerCursor().clickable { item.id?.let(onOpen) },
              headlineContent = { Text(text = {headline}) },{supporting}
          )
          HorizontalDivider()
          """.indent(ROW_INDENT).stripTrailing() + "\n";

    /**
     * The supporting line, emitted only when the entity displays more than one column.
     *
     * <p>
     * Blank columns are dropped before joining, not merely rendered empty: an absent value that still
     * contributes its separator reads as " · 180", which looks like a missing word rather than like a
     * record that simply has one fewer column.
     * </p>
     */
    private static final String SUPPORTING_TEMPLATE = "\n"
        + "        ".repeat(5)
        + "supportingContent = { Text(text = listOf({columns}).filter { it.isNotBlank() }"
        + ".joinToString(\" · \")) },";

    /** One card per record, its fields stacked and labelled. */
    private static final String CARD_ROW_TEMPLATE = """
                                                    ElevatedCard(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 4.dp)
                                                            .pointerCursor()
                                                            .clickable { item.id?.let(onOpen) },
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(16.dp),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            {cardFields}
                                                        }
                                                    }
                                                    """.indent(ROW_INDENT).stripTrailing() + "\n";

    /** The headline placeholder, carrying the record's identity column. */
    private static final String HEADLINE_KEY = "{headline}";

    /** The headline of a row whose entity displays no column: the record's identity. */
    private static final String IDENTITY = "(item.id ?: \"\")";

    /** The supporting-line placeholder, carrying the columns that describe the record. */
    private static final String SUPPORTING_KEY = "{supporting}";

    /** The indentation each card field sits at, matching the column it is emitted into. */
    private static final String CARD_FIELD_INDENT = "                            ";

    /** One labelled line of a card. */
    private static final String CARD_FIELD_TEMPLATE
        = "Text(text = uiText(\"{labelKey}\", \"{label}\"), style = MaterialTheme.typography.labelSmall)\n"
            + CARD_FIELD_INDENT
            + "Text(text = {display}, style = MaterialTheme.typography.bodyLarge)";

    /** The Material import only the card layout needs. */
    private static final String CARD_IMPORT_TEMPLATE = "import androidx.compose.foundation.layout.Arrangement\n"
        + "import androidx.compose.material3.ElevatedCard\n";

    /** The Material imports only the table layout needs. */
    private static final String TABLE_IMPORT_TEMPLATE
        = "import androidx.compose.material3.HorizontalDivider\n" + "import androidx.compose.material3.ListItem\n";

    /** The entity's simple name, from which a label's bundle key is derived. */
    private final String entity;

    /** The entity's resolved frontend view surface. */
    private final FrontendViewModel view;

    /** The picture leading each row, when the entity has one. */
    private final ComposeImageSection images;

    /**
     * Creates a renderer for the rows of an entity without a picture.
     *
     * @param entity the entity's simple name.
     * @param view   the entity's resolved frontend view surface.
     */
    ComposeListLayoutRenderer(final String entity, final FrontendViewModel view) {

        this(entity, view, new ComposeImageSection(null));
    }

    /**
     * Creates a renderer for the entity's list rows.
     *
     * @param entity the entity's simple name.
     * @param view   the entity's resolved frontend view surface.
     * @param images the picture leading each row; renders nothing when the entity has none.
     */
    ComposeListLayoutRenderer(final String entity, final FrontendViewModel view, final ComposeImageSection images) {

        this.entity = Objects.requireNonNull(entity, "entity");
        this.view = Objects.requireNonNull(view, "view");
        this.images = Objects.requireNonNull(images, "images");
    }

    /**
     * The Material imports the chosen layout needs.
     *
     * @return the imports, empty for the table layout.
     */
    String imports() {

        return GeneratedFragments.either(view.shape().isCardLayout(), CARD_IMPORT_TEMPLATE, TABLE_IMPORT_TEMPLATE);
    }

    /**
     * Renders one row of the list in the chosen layout.
     *
     * @param  columns supplies the comma-joined column accessors the table
     *                 layout renders on one line.
     * @return         the rendered row.
     */
    String row(final Supplier<String> columns) {

        if (view.shape().isCardLayout()) {

            return CARD_ROW_TEMPLATE.replace("{cardFields}", cardFields());
        }
        final List<FrontendFieldModel> displayed = ComposeResponseFields.readable(view.columnFields());

        if (displayed.isEmpty()) {

            return TABLE_ROW_TEMPLATE.replace(HEADLINE_KEY, IDENTITY)
                .replace(SUPPORTING_KEY, images.tableLeading(IDENTITY));
        }
        // The first declared column is the record's identity and the rest describe it, so they are
        // given different weight rather than joined into one string where a title and a duration
        // read as equally important.
        final String headline = accessorOf(displayed.get(0));
        final List<String> remaining = new ArrayList<>();

        for (final FrontendFieldModel field: displayed.subList(1, displayed.size())) {

            remaining.add(accessorOf(field));
        }
        final String supporting = GeneratedFragments.onlyIf(!remaining.isEmpty(),
            SUPPORTING_TEMPLATE.replace("{columns}", String.join(", ", remaining)));

        return TABLE_ROW_TEMPLATE.replace(HEADLINE_KEY, headline)
            .replace(SUPPORTING_KEY, supporting + images.tableLeading(headline));
    }

    // A layout listing no column still leads each card with something the row is known by: its identifier.
    private static String headlineOf(final List<FrontendFieldModel> fields) {

        if (fields.isEmpty()) {

            return IDENTITY;
        }
        return accessorOf(fields.getFirst());
    }

    /**
     * Reads a column for display, with an absent value rendered as nothing.
     *
     * <p>
     * {@code toString()} on a null reference produces the four characters
     * {@code null}, which is then shown to the person reading the list — a row
     * whose optional column is unset reads "null · 180". An empty string is what
     * "there is no value here" looks like, and the separator between columns is
     * joined afterwards, so a blank column simply collapses.
     * </p>
     *
     * @param  field The column being read.
     * @return       The Kotlin expression that reads it.
     */
    private static String accessorOf(final FrontendFieldModel field) {

        return ComposeFieldKind.itemDisplay(field);
    }

    private String cardFields() {

        final List<FrontendFieldModel> fields = ComposeResponseFields.readable(view.columnFields());
        final StringBuilder source = new StringBuilder(fields.size() * 64);
        final String headline = headlineOf(fields);

        source.append(images.cardLeading(headline));

        for (final FrontendFieldModel field: fields) {

            if (source.length() > 0) {

                source.append('\n').append(CARD_FIELD_INDENT);
            }
            source.append(CARD_FIELD_TEMPLATE.replace("{label}", field.label())
                .replace("{labelKey}", TranslationTemplateWriter.fieldKey(entity, field.name()))
                .replace("{display}", ComposeFieldKind.itemDisplay(field)));
        }

        return source.toString();
    }
}
