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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shipped form template for a field shown with a to-one relationship, to prove the field is on the form
 * only while the relationship has a value, that choosing or clearing the relationship asks the server for the field
 * without inline script, and that a hidden field puts nothing in the form.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxConditionalFieldFormTest {

    /** The form's route base, relative so no servlet context is needed to resolve it. */
    private static final String BASE_PATH = "ui/tickets";

    /** The form page. */
    private static final String FORM_TEMPLATE = "ultima-nexus-frontend/form";

    /** The fragment within it, selected so the surrounding layout is not resolved. */
    private static final String FORM_FRAGMENT = "form";

    /** The fragment refreshing the fields shown with a relationship. */
    private static final String DEPENDENTS_FRAGMENT = "dependents";

    /** The identifier of the team. */
    private static final String OPS = "ops";

    /** The relationship's label. */
    private static final String TEAM_LABEL = "Team";

    /** The wrapper the field is rendered in. */
    private static final String ROOM_WRAPPER = "id=\"un-field-room\"";

    /** The room an edited ticket has. */
    private static final String ROOM_B2 = "B2";

    /** The value an edited ticket's room has. */
    private static final String ROOM_VALUE = "value=\"B2\"";

    /** Marks a fragment as a replacement of an element already on the page. */
    private static final String REPLACEMENT = "hx-swap-oob=\"true\"";

    /** Runs of white space the rendered markup is flattened by. */
    private static final String WHITESPACE = "\\s+";

    /** The relationship's field name. */
    private static final String TEAM = "team";

    /** The field shown with it. */
    private static final String ROOM = "room";

    /** The input the field is edited with. */
    private static final String ROOM_INPUT = "<input type=\"text\" id=\"room\"";

    @Test
    void shouldLeaveTheFieldOutOfTheFormWhileTheRelationshipIsEmpty() {

        final String html = form(new Ticket(null, ROOM_B2));

        assertThat(html).doesNotContain(ROOM_INPUT).doesNotContain("name=\"room\"").doesNotContain(ROOM_B2);
    }

    @Test
    void shouldKeepAnEmptyPlaceholderSoTheFieldCanBeFetchedIntoIt() {

        assertThat(form(new Ticket(null, null))).contains(ROOM_WRAPPER);
    }

    @Test
    void shouldShowTheFieldOnceTheRelationshipHasValue() {

        final String html = form(new Ticket(new Team(OPS), ROOM_B2));

        assertThat(html).contains(ROOM_INPUT).contains(ROOM_VALUE);
    }

    @Test
    void shouldShowNoFieldOnCreateFormBeforeAnyRelationshipIsChosen() {

        assertThat(form(null)).doesNotContain(ROOM_INPUT);
    }

    @Test
    void shouldAskTheServerForTheFieldWhenTheRelationshipChangesWithoutInlineScript() {

        final String html = form(null);

        assertThat(html).containsPattern("<select[^>]*hx-get=\"ui/tickets/form/shown-with/team\"")
            .containsPattern("<select[^>]*hx-trigger=\"change\"")
            .containsPattern("<select[^>]*hx-swap=\"none\"")
            .containsPattern("<select[^>]*hx-include=\"#room\"")
            .doesNotContain("<script")
            .doesNotContain("onchange");
    }

    @Test
    void shouldAskForNothingFromPickerNoFieldIsShownWith() {

        final HtmxField<Ticket> plain = HtmxField.picker(TEAM, TEAM_LABEL, true, false, Ticket::team,
            () -> List.of(new FrontendOption(OPS, "Ops")));
        final String html = html(List.of(plain), null);

        assertThat(html).doesNotContain("hx-get").doesNotContain("hx-include");
    }

    @Test
    void shouldReplaceTheFieldWithItsInputOnceTheRelationshipIsChosen() {

        final String html = dependents(Map.of(TEAM, OPS, ROOM, ROOM_B2));

        assertThat(html).contains(ROOM_WRAPPER).contains(REPLACEMENT).contains(ROOM_INPUT).contains(ROOM_VALUE);
    }

    @Test
    void shouldReplaceTheFieldWithNothingOnceTheRelationshipIsCleared() {

        final String html = dependents(Map.of(TEAM, "", ROOM, ROOM_B2));

        assertThat(html).contains(ROOM_WRAPPER).contains(REPLACEMENT).doesNotContain("<input").doesNotContain(ROOM_B2);
    }

    @Test
    void shouldReplaceNothingWhenNoFieldIsShownWithTheRelationship() {

        final Context context = new Context();
        context.setVariables(HtmxViewSupport.dependentsModel(BASE_PATH, fields(), ROOM, Map.of()));

        assertThat(ShippedTemplates.engine()
            .process(FORM_TEMPLATE, Set.of(DEPENDENTS_FRAGMENT), context)
            .replaceAll(WHITESPACE, "")).isEmpty();
    }

    private static List<HtmxField<Ticket>> fields() {

        final HtmxField<Ticket> team = HtmxField.picker(TEAM, TEAM_LABEL, true, false, Ticket::team,
            () -> List.of(new FrontendOption(OPS, "Operations")));
        final HtmxField<Ticket> room = new HtmxField<Ticket>(ROOM, "Room", true, Ticket::room).shownWith(TEAM);
        return List.of(team, room);
    }

    private static String dependents(final Map<String, String> submitted) {

        final Context context = new Context();
        context.setVariables(HtmxViewSupport.dependentsModel(BASE_PATH, fields(), TEAM, submitted));
        return ShippedTemplates.engine()
            .process(FORM_TEMPLATE, Set.of(DEPENDENTS_FRAGMENT), context)
            .replaceAll(WHITESPACE, " ");
    }

    private static String form(final @Nullable Ticket existing) {

        return html(fields(), existing);
    }

    private static String html(final List<HtmxField<Ticket>> fields, final @Nullable Ticket existing) {

        final Context context = new Context();
        context.setVariables(HtmxViewSupport.formModel("Tickets", BASE_PATH, BASE_PATH, fields, existing));
        return ShippedTemplates.engine()
            .process(FORM_TEMPLATE, Set.of(FORM_FRAGMENT), context)
            .replaceAll(WHITESPACE, " ");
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
}
