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
import java.util.concurrent.CopyOnWriteArrayList;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.TextField;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving the Vaadin form picks a to-one relationship from the related rows, in a real UI
 * session: what the drop-down offers, what an edited row starts on, and what the form submits.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PickerFormViewIT extends BrowserlessTest {

    /** The relationship's field name. */
    private static final String TEAM = "team";

    /** The text field beside it. */
    private static final String TITLE = "title";

    /** The id the edited ticket carries. */
    private static final String TICKET_ID = "ticket-1";

    /** The identifier of the team an edited ticket is filed under but the viewer may not read. */
    private static final String HIDDEN = "hidden";

    /** The identifier of the second team. */
    private static final String DOCS_ID = "docs";

    /** The label of the first team. */
    private static final String OPERATIONS_LABEL = "Operations";

    /** The title of the ticket the loader answers. */
    private static final String PRINTER_JAM = "Printer jam";

    /** The first team on offer. */
    private static final FrontendOption OPERATIONS = new FrontendOption("ops", OPERATIONS_LABEL);

    /** The second team on offer. */
    private static final FrontendOption DOCS = new FrontendOption(DOCS_ID, "Docs");

    /** The team added after the form was first opened. */
    private static final FrontendOption NEWCOMERS = new FrontendOption("new", "Newcomers");

    /** The teams on offer, read afresh whenever a form opens. */
    private static final List<FrontendOption> TEAMS = new CopyOnWriteArrayList<>();

    @Test
    void shouldOfferTheRelatedRowsLabelledByTheirNames() {

        show(null);

        assertThat(picker().getListDataView().getItems()).containsExactly(OPERATIONS, DOCS);
        assertThat(picker().getItemLabelGenerator().apply(OPERATIONS)).isEqualTo(OPERATIONS_LABEL);
        assertThat(picker().getValue()).isNull();
    }

    @Test
    void shouldSubmitTheIdentifierOfTheChosenRowAndNotItsLabel() {

        final TicketFormView form = show(null);
        test(find(TextField.class).id(AbstractEntityFormView.INPUT_ID_PREFIX + TITLE)).setValue(PRINTER_JAM);
        picker().setValue(DOCS);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).singleElement().satisfies(values -> assertThat(values).containsEntry(TEAM, DOCS_ID));
    }

    @Test
    void shouldSubmitNothingWhenNoRowIsChosen() {

        final TicketFormView form = show(null);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).singleElement().satisfies(values -> assertThat(values).containsEntry(TEAM, ""));
    }

    @Test
    void shouldStartOnTheRowAnEditedRecordAlreadyHas() {

        final TicketFormView form = show(TICKET_ID);

        assertThat(picker().getValue()).isEqualTo(OPERATIONS);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.updated).singleElement().satisfies(values -> assertThat(values).containsEntry(TEAM, "ops"));
    }

    @Test
    void shouldKeepAnEditedRecordsRowThatIsNoLongerOffered() {

        final TicketFormView form = show(HIDDEN + "-team-ticket");

        assertThat(picker().getValue()).isEqualTo(new FrontendOption(HIDDEN, HIDDEN));

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.updated).singleElement().satisfies(values -> assertThat(values).containsEntry(TEAM, HIDDEN));
    }

    @Test
    void shouldReadTheChoicesAgainEachTimeTheFormIsOpened() {

        final TicketFormView form = show(null);
        TEAMS.add(NEWCOMERS);

        form.setParameter(null, null);

        assertThat(picker().getListDataView().getItems()).contains(NEWCOMERS);
    }

    @Test
    void shouldMarkRequiredRelationshipAndKeepTheFormFromSubmittingWithoutChoice() {

        final TicketFormView form = show(null, true);

        assertThat(picker().isRequiredIndicatorVisible()).isTrue();

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).isEmpty();
        assertThat(picker().isInvalid()).isTrue();
        assertThat(picker().getErrorMessage()).isNotBlank();
    }

    @Test
    void shouldSubmitRequiredRelationshipOnceRowIsChosen() {

        final TicketFormView form = show(null, true);
        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();
        picker().setValue(DOCS);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(picker().isInvalid()).isFalse();
        assertThat(form.created).singleElement().satisfies(values -> assertThat(values).containsEntry(TEAM, DOCS_ID));
    }

    @Test
    void shouldNotMarkRelationshipThatMayBeEmpty() {

        show(null);

        assertThat(picker().isRequiredIndicatorVisible()).isFalse();
    }

    private TicketFormView show(final @Nullable String id) {

        return show(id, false);
    }

    private TicketFormView show(final @Nullable String id, final boolean required) {

        final TicketFormView form = new TicketFormView(required);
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
     * @param title the ticket's title.
     * @param team  its team.
     */
    private record Ticket(String title, @Nullable Team team) {}

    /**
     * The related row a ticket points at.
     *
     * @param id   the identifier.
     * @param name the label.
     */
    private record Team(String id, String name) {}

    /** A form over the ticket, recording what each save would have written. */
    private static final class TicketFormView extends AbstractEntityFormView<Ticket> {

        @Serial
        private static final long serialVersionUID = 1L;

        /** The values each create submitted. */
        private final List<Map<String, @Nullable String>> created;

        /** The values each update submitted. */
        private final List<Map<String, @Nullable String>> updated;

        TicketFormView(final boolean required) {

            this(required, new ArrayList<>(), new ArrayList<>());
        }

        private TicketFormView(
            final boolean required, final List<Map<String, @Nullable String>> created,
            final List<Map<String, @Nullable String>> updated) {

            super(
                List.of(new FrontendFormField<>(TITLE, "Title", true, Ticket::title),
                    FrontendFormField.picker(TEAM, "Team", true, required, Ticket::team, () -> List.copyOf(TEAMS))),
                created::add, (id, values) -> updated.add(values), TicketFormView::load, () -> {

                    // Cancelling navigates nowhere in these cases.
                });
            TEAMS.clear();
            TEAMS.addAll(List.of(OPERATIONS, DOCS));
            this.created = created;
            this.updated = updated;
        }

        private static Ticket load(final String id) {

            if (id.startsWith(HIDDEN)) {

                return new Ticket("Hidden", new Team(HIDDEN, HIDDEN));
            }
            return new Ticket(PRINTER_JAM, new Team("ops", OPERATIONS_LABEL));
        }
    }
}
