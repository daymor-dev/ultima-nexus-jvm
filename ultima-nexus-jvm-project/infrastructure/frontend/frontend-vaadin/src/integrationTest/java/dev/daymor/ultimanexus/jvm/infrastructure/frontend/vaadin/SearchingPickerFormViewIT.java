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
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.Query;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPickerSearch;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving the Vaadin form searches the rows of a to-one relationship as the viewer types, in a real
 * UI session: the drop-down loads only one bounded page of what matches, keeps the row a record already has whatever
 * is typed, and submits the identifier of the row chosen.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SearchingPickerFormViewIT extends BrowserlessTest {

    /** The identifier of the team past the first page. */
    private static final String ARCHIVE_ID = "arc";

    /** The label of the team past the first page. */
    private static final String ARCHIVE_LABEL = "Archive";

    /** What is typed to find it. */
    private static final String TYPED_ARCHIVE = "arch";

    /** The identifier of a team nobody can read. */
    private static final String GONE = "gone";

    /** The relationship's field name. */
    private static final String TEAM = "team";

    /** The first team on the first page. */
    private static final FrontendOption OPERATIONS = new FrontendOption("ops", "Operations");

    /** A team past the first page. */
    private static final FrontendOption ARCHIVE = new FrontendOption(ARCHIVE_ID, ARCHIVE_LABEL);

    /** Every team the search knows. */
    private static final List<FrontendOption> TEAMS = List.of(OPERATIONS, ARCHIVE);

    /** More rows than the search answers, so only the search bounds a page. */
    private static final int LIMIT = 50;

    /** The terms the search was asked for, in order. */
    private static final List<String> ASKED = new CopyOnWriteArrayList<>();

    @Test
    void shouldAskTheSearchForTheFirstPageWhenTheFormOpens() {

        ASKED.clear();
        show(null);

        assertThat(items("")).containsExactly(OPERATIONS);
        assertThat(ASKED).containsOnly("");
    }

    @Test
    void shouldAskTheSearchForTheRowsMatchingWhatWasTyped() {

        show(null);

        assertThat(items(TYPED_ARCHIVE)).containsExactly(ARCHIVE);
        assertThat(ASKED).contains(TYPED_ARCHIVE);
    }

    @Test
    void shouldNeverLoadMoreThanThePageTheSearchAnswers() {

        show(null);

        assertThat(fetch(1, "")).isEmpty();
    }

    @Test
    void shouldKeepTheRowRecordAlreadyHasAlthoughItIsPastTheFirstPage() {

        final PlainForm form = show("has-archive");

        assertThat(picker().getValue()).isEqualTo(ARCHIVE);
        assertThat(picker().getItemLabelGenerator().apply(picker().getValue())).isEqualTo(ARCHIVE_LABEL);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.updated).singleElement()
            .satisfies(values -> assertThat(values).containsEntry(TEAM, ARCHIVE_ID));
    }

    @Test
    void shouldSubmitTheIdentifierOfTheRowChosenFromTheSearch() {

        final PlainForm form = show(null);
        picker().setValue(ARCHIVE);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).singleElement()
            .satisfies(values -> assertThat(values).containsEntry(TEAM, ARCHIVE_ID));
    }

    @Test
    void shouldKeepRowTheViewerMayNoLongerReadUnderItsIdentifier() {

        show("has-gone");

        assertThat(picker().getValue()).isEqualTo(new FrontendOption(GONE, GONE));
    }

    private List<FrontendOption> items(final String typed) {

        return fetch(0, typed);
    }

    @SuppressWarnings("unchecked")
    private List<FrontendOption> fetch(final int offset, final String typed) {

        final DataProvider<FrontendOption, String> provider
            = (DataProvider<FrontendOption, String>) picker().getDataProvider();
        return provider.fetch(new Query<>(offset, LIMIT, List.of(), null, typed)).toList();
    }

    private static FrontendPickerSearch search() {

        return new FrontendPickerSearch(term -> {

            ASKED.add(term);

            if (term.isEmpty()) {

                return List.of(OPERATIONS);
            }
            return TEAMS.stream()
                .filter(option -> option.label().toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)))
                .toList();
        }, id -> TEAMS.stream().filter(option -> option.id().equals(id)).findFirst().orElse(null));
    }

    private PlainForm show(final @Nullable String id) {

        final PlainForm form = new PlainForm();
        UI.getCurrent().add(form);
        form.setParameter(null, id);
        return form;
    }

    @SuppressWarnings("unchecked")
    private ComboBox<FrontendOption> picker() {

        return find(ComboBox.class).id(AbstractEntityFormView.INPUT_ID_PREFIX + TEAM);
    }

    /**
     * A ticket as the form edits it.
     *
     * @param team its team.
     */
    private record Ticket(@Nullable Team team) {}

    /**
     * The related row a ticket points at.
     *
     * @param id the identifier.
     */
    private record Team(String id) {}

    /** A form over the ticket, recording what each save would have written. */
    private static final class PlainForm extends AbstractEntityFormView<Ticket> {

        @Serial
        private static final long serialVersionUID = 1L;

        /** The values each create submitted. */
        private final List<Map<String, @Nullable String>> created;

        /** The values each update submitted. */
        private final List<Map<String, @Nullable String>> updated;

        PlainForm() {

            this(new ArrayList<>(), new ArrayList<>());
        }

        private PlainForm(
            final List<Map<String, @Nullable String>> created, final List<Map<String, @Nullable String>> updated) {

            super(List.of(FrontendFormField.<Ticket>searchingPicker(TEAM, "Team", true, false, Ticket::team, search())),
                created::add, (id, values) -> updated.add(values), PlainForm::load, () -> {

                    // Cancelling navigates nowhere in these cases.
                });
            this.created = created;
            this.updated = updated;
        }

        private static Ticket load(final String id) {

            return new Ticket(new Team(id.substring("has-".length()).replace("archive", ARCHIVE_ID)));
        }
    }
}
