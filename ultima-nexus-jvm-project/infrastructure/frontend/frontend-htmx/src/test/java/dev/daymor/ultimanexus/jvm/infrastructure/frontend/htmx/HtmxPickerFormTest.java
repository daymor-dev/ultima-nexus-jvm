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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shipped form template for an entity with a to-one relationship, to prove the form offers the related
 * rows, shows each by its label, submits its identifier, and starts on the row an edited record already has.
 *
 * <p>
 * The template is rendered rather than read, because a Thymeleaf condition that never matches is indistinguishable
 * from a correct one in the source.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxPickerFormTest {

    /** The form's route base, relative so no servlet context is needed to resolve it. */
    private static final String BASE_PATH = "ui/tickets";

    /** The form page. */
    private static final String FORM_TEMPLATE = "ultima-nexus-frontend/form";

    /** The fragment within it, selected so the surrounding layout is not resolved. */
    private static final String FORM_FRAGMENT = "form";

    /** Closes a choice. */
    private static final String OPTION_END = "</option>";

    /** The second team's identifier. */
    private static final String DOCS_ID = "docs";

    /** The second team's label. */
    private static final String DOCS_LABEL = "Docs";

    /** The field's label. */
    private static final String TEAM_LABEL = "Team";

    /** The relationship's field name. */
    private static final String TEAM = "team";

    /** The first team on offer. */
    private static final FrontendOption OPERATIONS = new FrontendOption("ops", "Operations");

    /** The second team on offer. */
    private static final FrontendOption DOCS = new FrontendOption(DOCS_ID, DOCS_LABEL);

    @Test
    void shouldRenderDropDownOfRelatedRowsSubmittingTheirIdentifiers() {

        final String html = render(null);

        assertThat(html).contains("<select")
            .contains("name=\"team\"")
            .contains("value=\"ops\">Operations</option>")
            .contains("value=\"docs\">" + DOCS_LABEL + OPTION_END)
            .doesNotContain("type=\"text\" id=\"team\"");
    }

    @Test
    void shouldStartOnTheRowAnEditedRecordAlreadyHas() {

        final String html = render(new Ticket(new Team(DOCS_ID, DOCS_LABEL)));

        assertThat(html).contains("value=\"docs\" selected=\"selected\">" + DOCS_LABEL + OPTION_END)
            .doesNotContain("value=\"ops\" selected");
    }

    @Test
    void shouldKeepAnEditedRecordsRowThatIsNoLongerOffered() {

        final String html = render(new Ticket(new Team("hidden", "Hidden")));

        assertThat(html).contains("value=\"hidden\" selected=\"selected\">hidden</option>");
    }

    @Test
    void shouldOfferNoRowAsFirstChoiceSoRelationshipCanBeCleared() {

        final String html = render(null);

        assertThat(html).contains("<option value=\"\"></option>");
    }

    @Test
    void shouldReadTheChoicesAgainForEveryRendering() {

        final List<FrontendOption> offered = new ArrayList<>(List.of(OPERATIONS));
        final HtmxField<Ticket> field
            = HtmxField.picker(TEAM, TEAM_LABEL, true, false, Ticket::team, () -> List.copyOf(offered));

        final String first = html(field, null);
        offered.add(DOCS);
        final String second = html(field, null);

        assertThat(first).doesNotContain(DOCS_LABEL);
        assertThat(second).contains(DOCS_LABEL);
    }

    @Test
    void shouldAskForChoiceBeforeSubmittingWhenTheRelationshipIsRequired() {

        final String html
            = html(HtmxField.picker(TEAM, TEAM_LABEL, true, true, Ticket::team, () -> List.of(OPERATIONS, DOCS)), null);

        assertThat(html).containsPattern("<select[^>]*required=\"required\"");
    }

    @Test
    void shouldNotAskForChoiceWhenTheRelationshipMayBeEmpty() {

        assertThat(render(null)).doesNotContain("required");
    }

    private static String render(final @Nullable Ticket existing) {

        return html(HtmxField.picker(TEAM, TEAM_LABEL, true, false, Ticket::team, () -> List.of(OPERATIONS, DOCS)),
            existing);
    }

    private static String html(final HtmxField<Ticket> field, final @Nullable Ticket existing) {

        final Context context = new Context();
        context.setVariables(HtmxViewSupport.formModel("Tickets", BASE_PATH, BASE_PATH, List.of(field), existing));
        return ShippedTemplates.engine().process(FORM_TEMPLATE, Set.of(FORM_FRAGMENT), context).replaceAll("\\s+", " ");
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
     * @param id   the identifier.
     * @param name the label.
     */
    private record Team(String id, String name) {}
}
