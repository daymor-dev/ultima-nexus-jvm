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
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPickerSearch;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Renders the shipped form template for a to-one relationship whose rows are searched by typing, to prove the form
 * offers one page of rows with a search box that asks the server, keeps the chosen row, and never submits the search
 * box with the form.
 *
 * <p>
 * The template is rendered rather than read, because a Thymeleaf condition that never matches is indistinguishable
 * from a correct one in the source.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxSearchingPickerFormTest {

    /** The form's route base, relative so no servlet context is needed to resolve it. */
    private static final String BASE_PATH = "ui/tickets";

    /** The form page. */
    private static final String FORM_TEMPLATE = "ultima-nexus-frontend/form";

    /** The fragment within it, selected so the surrounding layout is not resolved. */
    private static final String FORM_FRAGMENT = "form";

    /** The fragment refilling the drop-down. */
    private static final String OPTIONS_FRAGMENT = "pickerOptions";

    /** The label of the team past the first page. */
    private static final String ARCHIVE_LABEL = "Archive";

    /** The field's label. */
    private static final String TEAM_LABEL = "Team";

    /** A text field's name. */
    private static final String TITLE = "title";

    /** Runs of white space the rendered markup is flattened by. */
    private static final String WHITESPACE = "\\s+";

    /** The first team as the drop-down renders it. */
    private static final String OPERATIONS_CHOICE = "value=\"ops\">Operations</option>";

    /** The relationship's field name. */
    private static final String TEAM = "team";

    /** A team on the first page. */
    private static final FrontendOption OPERATIONS = new FrontendOption("ops", "Operations");

    /** A team past the first page. */
    private static final FrontendOption ARCHIVE = new FrontendOption("arc", ARCHIVE_LABEL);

    /** The teams the search knows, with a label by identifier. */
    private static final List<FrontendOption> TEAMS = List.of(OPERATIONS, ARCHIVE);

    @Test
    void shouldAskTheServerForTheRowsMatchingWhatIsTypedAboveTheDropDown() {

        final String html = form(null);

        assertThat(html).containsPattern("<input type=\"search\"[^>]*name=\"un-q\"")
            .containsPattern("<input type=\"search\"[^>]*hx-get=\"ui/tickets/form/picker/team\"")
            .containsPattern("<input type=\"search\"[^>]*hx-target=\"#team\"")
            .containsPattern("<input type=\"search\"[^>]*hx-include=\"#team\"")
            .containsPattern("<input type=\"search\"[^>]*hx-trigger=\"input changed delay:300ms\"");
    }

    // An input with no form to belong to is neither submitted nor answers Enter by saving the form.
    @Test
    void shouldKeepTheSearchBoxOutOfTheFormItSitsIn() {

        assertThat(form(null)).containsPattern("<input type=\"search\"[^>]*form=\"un-no-form\"");
    }

    @Test
    void shouldOfferTheFirstPageOfRowsWithoutLoadingTheRest() {

        final String html = form(null);

        assertThat(html).contains(OPERATIONS_CHOICE).doesNotContain(ARCHIVE_LABEL);
    }

    @Test
    void shouldKeepTheRowThatIsChosenAlthoughItIsPastTheFirstPage() {

        final String html = form(new Ticket(new Team("arc")));

        assertThat(html).contains("value=\"arc\" selected=\"selected\">Archive</option>").contains(OPERATIONS_CHOICE);
    }

    @Test
    void shouldOfferNoSearchBoxForPickerThatListsEveryRow() {

        final HtmxField<Ticket> field
            = HtmxField.picker(TEAM, TEAM_LABEL, true, false, Ticket::team, () -> List.of(OPERATIONS));

        assertThat(html(field, null)).doesNotContain("type=\"search\"");
    }

    @Test
    void shouldAnswerTheRowsMatchingWhatWasTypedAndKeepTheChosenRow() {

        final Context context = new Context();
        context.setVariables(HtmxViewSupport.pickerModel(List.of(searching()), TEAM, "arch", "ops"));

        final String html = ShippedTemplates.engine()
            .process(FORM_TEMPLATE, Set.of(OPTIONS_FRAGMENT), context)
            .replaceAll(WHITESPACE, " ");

        assertThat(html).contains("<option value=\"\"></option>")
            .contains("value=\"arc\">Archive</option>")
            .contains("value=\"ops\" selected=\"selected\">Operations</option>");
    }

    @Test
    void shouldAnswerTheChosenRowByItsIdentifierWhenTheSearchDoesNotKnowIt() {

        final Map<String, Object> model = HtmxViewSupport.pickerModel(List.of(searching()), TEAM, "zzz", "gone");

        assertThat(model.get("options").toString()).contains("value=gone").contains("selected=true");
    }

    @Test
    void shouldRefuseToSearchFieldThatIsNotSearchingPicker() {

        final HtmxField<Ticket> plain = new HtmxField<>(TITLE, "Title", true, ticket -> "x");

        assertThatThrownBy(() -> HtmxViewSupport.pickerModel(List.of(plain), TITLE, "x", ""))
            .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> HtmxViewSupport.pickerModel(List.<HtmxField<Ticket>>of(), TEAM, "x", ""))
            .isInstanceOf(NotFoundException.class);
    }

    private static HtmxField<Ticket> searching() {

        final FrontendPickerSearch search = new FrontendPickerSearch(term -> TEAMS.stream()
            .filter(option -> option.label().toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)))
            .toList(), id -> TEAMS.stream().filter(option -> option.id().equals(id)).findFirst().orElse(null));
        return HtmxField.searchingPicker(TEAM, TEAM_LABEL, true, false, Ticket::team, search);
    }

    // The first page is what a blank search finds: the first team only.
    private static String form(final @Nullable Ticket existing) {

        final FrontendPickerSearch firstPageOnly = new FrontendPickerSearch(term -> List.of(OPERATIONS),
            id -> TEAMS.stream().filter(option -> option.id().equals(id)).findFirst().orElse(null));
        return html(HtmxField.searchingPicker(TEAM, TEAM_LABEL, true, false, Ticket::team, firstPageOnly), existing);
    }

    private static String html(final HtmxField<Ticket> field, final @Nullable Ticket existing) {

        final Context context = new Context();
        context.setVariables(HtmxViewSupport.formModel("Tickets", BASE_PATH, BASE_PATH, List.of(field), existing));
        return ShippedTemplates.engine()
            .process(FORM_TEMPLATE, Set.of(FORM_FRAGMENT), context)
            .replaceAll(WHITESPACE, " ");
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
}
