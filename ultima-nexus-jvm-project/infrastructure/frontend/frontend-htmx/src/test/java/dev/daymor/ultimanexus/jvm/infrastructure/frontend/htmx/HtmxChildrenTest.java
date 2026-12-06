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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendChildrenAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildField;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildRow;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the htmx ordered-children editor: how a posted form is read and its one action applied, and what the shipped
 * fragment renders for the list.
 *
 * <p>
 * The fragment is rendered rather than read, because a Thymeleaf condition that never matches is indistinguishable
 * from a correct one in the source.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxChildrenTest {

    /** The editor fragment's template. */
    private static final String TEMPLATE = "ultima-nexus-frontend/children";

    /** The fragment within it. */
    private static final String FRAGMENT = "children";

    /** The action parameter. */
    private static final String ACTION = HtmxChildren.ACTION_PARAM;

    /** The input every row carries. */
    private static final String TITLE = "title";

    /** Posted: the first row's text. */
    private static final String ROW0_TITLE = "row[0].title";

    /** Posted: the second row's text. */
    private static final String ROW1_TITLE = "row[1].title";

    /** Posted: the first row's identifier. */
    private static final String ROW0_ID = "row[0].id";

    /** Posted: the second row's identifier. */
    private static final String ROW1_ID = "row[1].id";

    /** The notice of a stored list. */
    private static final String STATUS = "role=\"status\"";

    /** The parent entity. */
    private static final String SHELF = "Shelf";

    /** Three rows. */
    private static final int THREE = 3;

    /** The first book. */
    private static final String DUNE = "Dune";

    /** The second book. */
    private static final String EMMA = "Emma";

    /** Where the editor posts. */
    private static final String PATH = "ui/shelves/7/children/books";

    /** The inputs of a row. */
    private static final List<UiChildField> FIELDS = List.of(new UiChildField(TITLE, "Title", true));

    @Test
    void shouldReadTheRowsInTheOrderTheirIndexesGive() {

        final HtmxChildrenSubmission submission
            = HtmxChildren.read(Map.of(ROW1_TITLE, EMMA, ROW1_ID, "b", ROW0_TITLE, DUNE, ROW0_ID, "a"), FIELDS);

        assertThat(submission.rows()).extracting(UiChildRow::id).containsExactly("a", "b");
        assertThat(submission.rows()).extracting(row -> row.text(TITLE)).containsExactly(DUNE, EMMA);
        assertThat(submission.save()).isFalse();
    }

    @Test
    void shouldReadRowWithNoIdentifierAsAddedAndIgnoreWhatIsNotAnInput() {

        final HtmxChildrenSubmission submission
            = HtmxChildren.read(Map.of(ROW0_ID, "", ROW0_TITLE, DUNE, "row[0].surprise", "x", "_csrf", "t"), FIELDS);

        assertThat(submission.rows()).singleElement().satisfies(row -> {

            assertThat(row.id()).isNull();
            assertThat(row.values()).containsOnlyKeys(TITLE);
        });
    }

    @Test
    void shouldAddAnEmptyRowAtTheEnd() {

        final HtmxChildrenSubmission submission = HtmxChildren.read(posted(ACTION, "add"), FIELDS);

        assertThat(submission.rows()).hasSize(THREE);
        assertThat(submission.rows().get(2).isBlank()).isTrue();
        assertThat(submission.save()).isFalse();
    }

    @Test
    void shouldMoveRowUpAndDown() {

        assertThat(titles(HtmxChildren.read(posted(ACTION, "up:1"), FIELDS))).containsExactly(EMMA, DUNE);
        assertThat(titles(HtmxChildren.read(posted(ACTION, "down:0"), FIELDS))).containsExactly(EMMA, DUNE);
    }

    @Test
    void shouldLeaveTheFirstRowWhereItIsWhenMovedUp() {

        assertThat(titles(HtmxChildren.read(posted(ACTION, "up:0"), FIELDS))).containsExactly(DUNE, EMMA);
    }

    @Test
    void shouldRemoveRow() {

        assertThat(titles(HtmxChildren.read(posted(ACTION, "remove:0"), FIELDS))).containsExactly(EMMA);
    }

    @Test
    void shouldAskToStoreTheListOnSave() {

        final HtmxChildrenSubmission submission = HtmxChildren.read(posted(ACTION, "save"), FIELDS);

        assertThat(submission.save()).isTrue();
        assertThat(titles(submission)).containsExactly(DUNE, EMMA);
    }

    @Test
    void shouldRefuseAnActionItDoesNotKnow() {

        assertThatThrownBy(() -> HtmxChildren.read(posted(ACTION, "explode:0"), FIELDS))
            .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> HtmxChildren.read(posted(ACTION, "remove:9"), FIELDS))
            .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> HtmxChildren.read(posted(ACTION, "remove:x"), FIELDS))
            .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> HtmxChildren.read(posted(ACTION, "nonsense"), FIELDS))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldRenderRowPerChildWithItsIdentifierItsInputsAndItsControls() {

        final String html = render(false);

        assertThat(html).contains("id=\"un-children-books\"", "hx-post=\"" + PATH + "\"", "name=\"row[0].id\"",
            "value=\"a\"", "name=\"row[0].title\"", "value=\"Dune\"", "name=\"row[1].title\"", "value=\"Emma\"",
            "value=\"up:0\"", "value=\"down:1\"", "value=\"remove:1\"", "value=\"add\"", "value=\"save\"", ">Move up<",
            ">Move down<", ">Remove<", ">Add<", ">Save<");
    }

    @Test
    void shouldDisableMovingTheFirstRowUpAndTheLastRowDown() {

        final String html = render(false);

        assertThat(html).containsPattern("id=\"un-child-books-0-up\"[^>]*disabled")
            .containsPattern("id=\"un-child-books-1-down\"[^>]*disabled")
            .doesNotContainPattern("id=\"un-child-books-1-up\"[^>]*disabled");
    }

    @Test
    void shouldSayWhenTheListWasStored() {

        assertThat(render(true)).contains(STATUS, ">Saved<");
        assertThat(render(false)).doesNotContain(STATUS);
    }

    @Test
    void shouldLoadEveryEditorOnTheEditPage() {

        final Context context = new Context();
        context.setVariable(TITLE, "Shelves");
        context.setVariable("basePath", "ui/shelves");
        context.setVariable("action", "ui/shelves/7");
        context.setVariable("fields", List.of());
        context.setVariable("unChildrenPaths", List.of(PATH));

        final String html
            = ShippedTemplates.engine().process("ultima-nexus-frontend/form", Set.of("formContent"), context);

        assertThat(html).contains("hx-get=\"" + PATH + "\"", "hx-trigger=\"load\"");
    }

    private static Map<String, String> posted(final String key, final String value) {

        return Map.of(ROW0_ID, "a", ROW0_TITLE, DUNE, ROW1_ID, "b", ROW1_TITLE, EMMA, key, value);
    }

    private static List<String> titles(final HtmxChildrenSubmission submission) {

        return submission.rows().stream().map(row -> row.text(TITLE)).toList();
    }

    private static String render(final boolean saved) {

        final FrontendChildrenAccessor<String> accessor = new FrontendChildrenAccessor<>() {

            @Override
            public String name() {

                return "books";
            }

            @Override
            public String label() {

                return "Books";
            }

            @Override
            public List<UiChildField> fields() {

                return FIELDS;
            }

            @Override
            public List<UiChildRow> rows(final String parentId) {

                return List.of();
            }

            @Override
            public void replace(final String parentId, final List<UiChildRow> rows) {

                throw new AssertionError("nothing is stored by these tests");
            }
        };
        final Context context = new Context();
        context.setVariable(HtmxChildren.MODEL_KEY, view(accessor, saved));

        return ShippedTemplates.engine().process(TEMPLATE, Set.of(FRAGMENT), context).replaceAll("\\s+", " ");
    }

    private static HtmxChildrenView view(final FrontendChildrenAccessor<String> accessor, final boolean saved) {

        final List<UiChildRow> rows
            = List.of(new UiChildRow("a", Map.of(TITLE, DUNE)), new UiChildRow("b", Map.of(TITLE, EMMA)));

        if (saved) {

            return HtmxChildren.savedView(UiTextResolver.identity(), SHELF, accessor, PATH, rows);
        }
        return HtmxChildren.view(UiTextResolver.identity(), SHELF, accessor, PATH, rows);
    }
}
