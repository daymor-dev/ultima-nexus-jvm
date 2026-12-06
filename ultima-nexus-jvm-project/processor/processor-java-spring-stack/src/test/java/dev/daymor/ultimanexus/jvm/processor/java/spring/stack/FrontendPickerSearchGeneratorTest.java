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

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a generated web form searches the rows of a to-one relationship by typing when the related entity can
 * filter by the property that labels its rows, and lists every row it offers when it cannot.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendPickerSearchGeneratorTest {

    /** The accessor method listing every row of the team relationship. */
    private static final String TEAM_OPTIONS = "teamOptions";

    /** The handler refilling the drop-down. */
    private static final String PICKER_OPTIONS = "pickerOptions";

    /** The accessor method finding the rows matching what was typed. */
    private static final String TEAM_MATCHES = "teamMatches";

    /** The search a form field declares. */
    private static final String TEAM_SEARCH = "new FrontendPickerSearch(pickers::teamMatches, pickers::teamOption))";

    /** Reads a related row by the identifier the form submitted. */
    private static final String FIND_BY_IDENTIFIER = "identifier -> teamRows.findById(identifier))";

    /** Parses the submitted identifier. */
    private static final String PARSE = "value -> UUID.fromString(value), ";

    @Test
    void shouldSearchTheRelatedServiceForRowsWhoseLabelContainsWhatWasTyped() {

        final String accessor
            = FrontendPickerFixtures.sourceOf(FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
                FrontendPickerFixtures.filterableTeam(), true), FrontendPickerFixtures.ACCESSOR);

        assertThat(accessor).contains("public List<FrontendOption> teamMatches(final String term)")
            .contains("FilterCriterion.of(\"name\", Operator.I_CONTAINS, typed)")
            .contains("teamRows.findAll(new FilterRequest(criteria, false), FindAllQuery"
                + ".of(PageRequest.ofPage(1, ListReadable.DEFAULT_PAGE_CAP, false), Order.unsorted())).content()")
            .doesNotContain(TEAM_OPTIONS);
    }

    @Test
    void shouldReadTheChosenRowByIdentifierSoRowPastTheFirstPageCanBeChosen() {

        final String accessor
            = FrontendPickerFixtures.sourceOf(FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
                FrontendPickerFixtures.filterableTeam(), true), FrontendPickerFixtures.ACCESSOR);

        assertThat(accessor)
            .contains("FrontendPicker.<TeamEntity, UUID>found(id, \"team\", " + PARSE + FIND_BY_IDENTIFIER)
            .contains("FrontendPicker.<UUID>optionOf(id, \"name\", " + PARSE + FIND_BY_IDENTIFIER)
            .doesNotContain("FrontendPicker.chosen");
    }

    @Test
    void shouldDeclareTheSearchingPickerOnBothForms() {

        final List<JavaFile> files = FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
            FrontendPickerFixtures.filterableTeam(), true);

        assertThat(FrontendPickerFixtures.sourceOf(files, FrontendPickerFixtures.CONTROLLER))
            .contains("HtmxField.<TicketEntity>searchingPicker(\"team\", \"Team\", "
                + "true, true, TicketEntity::getTeam, "
                + TEAM_SEARCH);
        assertThat(FrontendPickerFixtures.sourceOf(files, FrontendPickerFixtures.FORM_VIEW))
            .contains("FrontendFormField.<TicketEntity>searchingPicker(\"team\", \"Team\", true, true, "
                + "TicketEntity::getTeam, "
                + TEAM_SEARCH);
    }

    @Test
    void shouldServeTheRowsMatchingWhatWasTypedToTheHtmxForm() {

        final JavaFile controller
            = FrontendPickerFixtures.file(FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
                FrontendPickerFixtures.filterableTeam(), true), FrontendPickerFixtures.CONTROLLER);
        final MethodSpec options = FrontendPickerFixtures.method(controller, PICKER_OPTIONS);

        assertThat(options.annotations).extracting(AnnotationSpec::toString)
            .anyMatch(annotation -> annotation.contains("GetMapping") && annotation.contains("/form/picker/{field}"));
        assertThat(options.toString()).contains("HtmxViewSupport.pickerModel(")
            .contains("HtmxViewSupport.PICKER_OPTIONS_VIEW");
    }

    @Test
    void shouldListEveryRowTheFormOffersWhenTheRelatedEntityDoesNotFilter() {

        final List<JavaFile> files = FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
            FrontendPickerFixtures.unfilterableTeam(), true);

        assertThat(FrontendPickerFixtures.sourceOf(files, FrontendPickerFixtures.ACCESSOR)).contains(TEAM_OPTIONS)
            .doesNotContain(TEAM_MATCHES);
        assertThat(FrontendPickerFixtures.sourceOf(files, FrontendPickerFixtures.CONTROLLER))
            .doesNotContain("searchingPicker")
            .doesNotContain(PICKER_OPTIONS);
    }

    @Test
    void shouldListEveryRowTheFormOffersWhenTheLabelIsNotOneTheRelatedEntityFiltersBy() {

        assertThat(FrontendPickerFixtures.sourceOf(FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
            FrontendPickerFixtures.teamFilterableByCodeOnly(), true), FrontendPickerFixtures.ACCESSOR))
            .contains(TEAM_OPTIONS)
            .doesNotContain(TEAM_MATCHES);
    }

    @Test
    void shouldListEveryRowTheFormOffersWhenTheRelatedIdentifierTypeIsUnknown() {

        assertThat(FrontendPickerFixtures.sourceOf(FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
            FrontendPickerFixtures.teamWithoutIdentifier(), true), FrontendPickerFixtures.ACCESSOR))
            .doesNotContain(TEAM_MATCHES);
    }

    @Test
    void shouldSearchThroughTheRelatedClientsTypedFilterWhenTheViewsAreClientBound() {

        final String accessor
            = FrontendPickerFixtures.sourceOf(FrontendPickerFixtures.generate(FrontendPickerFixtures.CLIENT,
                FrontendPickerFixtures.filterableTeam(), true), FrontendPickerFixtures.ACCESSOR);

        assertThat(accessor)
            .containsPattern("teamRows\\.findAll\\(new TeamFilterRequest\\((null, )*typed(, null)+\\), "
                + "null, ListReadable\\.DEFAULT_PAGE_CAP, null\\)\\.content\\(\\)")
            .contains(
                "FrontendPicker.<Team, UUID>foundReference(Team.class, id, \"team\", " + PARSE + FIND_BY_IDENTIFIER);
    }
}
