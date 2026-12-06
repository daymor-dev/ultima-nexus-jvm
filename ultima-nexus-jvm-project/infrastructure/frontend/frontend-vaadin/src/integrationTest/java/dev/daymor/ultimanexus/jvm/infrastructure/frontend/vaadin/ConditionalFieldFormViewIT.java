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
import java.util.Optional;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.TextField;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving a field shown with a to-one relationship is visible on the Vaadin form only while the
 * relationship has a value, in a real UI session: it appears when a row is chosen, disappears and empties when the
 * choice is cleared, starts as an edited record has it, and submits nothing while hidden.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConditionalFieldFormViewIT extends BrowserlessTest {

    /** The identifier of the ticket filed in a team. */
    private static final String FILED = "filed";

    /** The relationship's field name. */
    private static final String TEAM = "team";

    /** The field shown with it. */
    private static final String ROOM = "room";

    /** The team on offer. */
    private static final FrontendOption OPERATIONS = new FrontendOption("ops", "Operations");

    /** The room an edited ticket has. */
    private static final String ROOM_B2 = "B2";

    @Test
    void shouldHideTheFieldBeforeAnyRelationshipIsChosen() {

        show(null);

        assertThat(roomInput().isVisible()).isFalse();
    }

    @Test
    void shouldShowTheFieldOnceRowIsChosen() {

        show(null);

        teamInput().setValue(OPERATIONS);

        assertThat(roomInput().isVisible()).isTrue();
    }

    @Test
    void shouldHideAndEmptyTheFieldWhenTheChoiceIsCleared() {

        show(null);
        teamInput().setValue(OPERATIONS);
        roomInput().setValue(ROOM_B2);

        teamInput().clear();

        assertThat(roomInput().isVisible()).isFalse();
        assertThat(roomInput().getValue()).isEmpty();
    }

    @Test
    void shouldNotBringBackValueTypedUnderAnEarlierChoice() {

        show(null);
        teamInput().setValue(OPERATIONS);
        roomInput().setValue(ROOM_B2);
        teamInput().clear();

        teamInput().setValue(OPERATIONS);

        assertThat(roomInput().getValue()).isEmpty();
    }

    @Test
    void shouldStartAnEditedRecordWithTheFieldShownAndFilled() {

        show(FILED);

        assertThat(roomInput().isVisible()).isTrue();
        assertThat(roomInput().getValue()).isEqualTo(ROOM_B2);
    }

    @Test
    void shouldStartAnEditedRecordWithNoRelationshipWithTheFieldHiddenAndEmpty() {

        show("loose");

        assertThat(roomInput().isVisible()).isFalse();
        assertThat(roomInput().getValue()).isEmpty();
    }

    @Test
    void shouldSubmitTheFieldAsNullWhileItIsHidden() {

        final TicketFormView form = show(null);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).singleElement().satisfies(values -> assertThat(values).containsEntry(ROOM, null));
    }

    @Test
    void shouldSubmitWhatWasEnteredWhileItIsShown() {

        final TicketFormView form = show(null);
        teamInput().setValue(OPERATIONS);
        roomInput().setValue(ROOM_B2);

        test(find(Button.class).id(AbstractEntityFormView.SAVE_BUTTON_ID)).click();

        assertThat(form.created).singleElement().satisfies(values -> assertThat(values).containsEntry(ROOM, ROOM_B2));
    }

    private TicketFormView show(final @Nullable String id) {

        final TicketFormView form = new TicketFormView();
        UI.getCurrent().add(form);
        form.setParameter(null, id);
        return form;
    }

    @SuppressWarnings("unchecked")
    private ComboBox<FrontendOption> teamInput() {

        return find(ComboBox.class).id(AbstractEntityFormView.INPUT_ID_PREFIX + TEAM);
    }

    // A hidden component is not found by the tester, which sees only what a person could see.
    private TextField roomInput() {

        return (TextField) withId(UI.getCurrent(), AbstractEntityFormView.INPUT_ID_PREFIX + ROOM).orElseThrow();
    }

    private static Optional<Component> withId(final Component root, final String id) {

        if (root.getId().filter(id::equals).isPresent()) {

            return Optional.of(root);
        }
        return root.getChildren().map(child -> withId(child, id)).flatMap(Optional::stream).findFirst();
    }

    /**
     * A ticket as the form edits it.
     *
     * @param team its team.
     * @param room its room within the team.
     */
    private record Ticket(@Nullable Team team, @Nullable String room) {}

    /**
     * The related row a ticket points at.
     *
     * @param id the identifier.
     */
    private record Team(String id) {}

    /** A form over the ticket, recording what each save would have written. */
    private static final class TicketFormView extends AbstractEntityFormView<Ticket> {

        @Serial
        private static final long serialVersionUID = 1L;

        /** The values each create submitted. */
        private final List<Map<String, @Nullable String>> created;

        TicketFormView() {

            this(new ArrayList<>());
        }

        private TicketFormView(final List<Map<String, @Nullable String>> created) {

            super(
                List.of(FrontendFormField.picker(TEAM, "Team", true, false, Ticket::team, () -> List.of(OPERATIONS)),
                    new FrontendFormField<Ticket>(ROOM, "Room", true, Ticket::room).shownWith(TEAM)),
                created::add, (id, values) -> {

                    // Updates are not the subject of these cases.
                }, TicketFormView::load, () -> {

                    // Cancelling navigates nowhere in these cases.
                });
            this.created = created;
        }

        private static Ticket load(final String id) {

            if (FILED.equals(id)) {

                return new Ticket(new Team("ops"), ROOM_B2);
            }
            return new Ticket(null, ROOM_B2);
        }
    }
}
