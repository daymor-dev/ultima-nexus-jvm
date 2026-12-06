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
 * Tests that a field shown with a to-one relationship is declared, and assembled, as conditional on it on the Vaadin
 * and htmx forms.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendConditionalFieldGeneratorTest {

    /** The field shown with the relationship. */
    private static final String LOCATION = "location";

    /** The handler fetching the fields shown with a relationship. */
    private static final String SHOWN_WITH = "shownWith";

    /** The tail of the location field's declaration. */
    private static final String LOCATION_SHOWN_WITH_TEAM = "TicketEntity::getLocation).shownWith(\"team\")";

    /** The annotation mapping a read. */
    private static final String GET_MAPPING = "GetMapping";

    @Test
    void shouldDeclareFieldShownWithRelationshipAsConditionalOnBothForms() {

        final List<JavaFile> files = FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
            FrontendPickerFixtures.filterableTeam(), true);

        assertThat(FrontendPickerFixtures.sourceOf(files, FrontendPickerFixtures.CONTROLLER))
            .contains("new HtmxField<>(\"location\", \"Location\", true, " + LOCATION_SHOWN_WITH_TEAM);
        assertThat(FrontendPickerFixtures.sourceOf(files, FrontendPickerFixtures.FORM_VIEW))
            .contains("new FrontendFormField<>(\"location\", \"Location\", true, " + LOCATION_SHOWN_WITH_TEAM);
    }

    @Test
    void shouldAssembleFieldShownWithRelationshipAsNullWhileTheRelationshipIsEmpty() {

        final List<JavaFile> files = FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
            FrontendPickerFixtures.filterableTeam(), true);

        assertThat(FrontendPickerFixtures.sourceOf(files, FrontendPickerFixtures.CONTROLLER))
            .contains("team == null || team.isBlank() ? null : location");
        assertThat(FrontendPickerFixtures.sourceOf(files, FrontendPickerFixtures.FORM_VIEW)).contains(
            "values.get(\"team\") == null || values.get(\"team\").isBlank() ? null : values.get(\"location\")");
    }

    @Test
    void shouldAcceptNoValueForFieldShownWithRelationship() {

        final MethodSpec create = FrontendPickerFixtures
            .method(FrontendPickerFixtures.file(FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
                FrontendPickerFixtures.filterableTeam(), true), FrontendPickerFixtures.CONTROLLER), "create");

        assertThat(create.parameters.stream().filter(parameter -> LOCATION.equals(parameter.name)).findFirst()).get()
            .satisfies(parameter -> assertThat(parameter.annotations).extracting(AnnotationSpec::toString)
                .contains("@org.springframework.web.bind.annotation.RequestParam(value = \"location\", "
                    + "required = false)"));
    }

    @Test
    void shouldFetchTheFieldsShownWithRelationshipWhenItsChoiceChanges() {

        final MethodSpec shownWith = FrontendPickerFixtures
            .method(FrontendPickerFixtures.file(FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
                FrontendPickerFixtures.filterableTeam(), true), FrontendPickerFixtures.CONTROLLER), SHOWN_WITH);

        assertThat(shownWith.annotations).extracting(AnnotationSpec::toString)
            .anyMatch(
                annotation -> annotation.contains(GET_MAPPING) && annotation.contains("/form/shown-with/{relation}"));
        assertThat(shownWith.toString()).contains("HtmxViewSupport.dependentsModel(\"/ui/tickets\"")
            .contains("HtmxViewSupport.DEPENDENTS_VIEW");
    }

    @Test
    void shouldFetchNothingWhenNoFieldIsShownWithRelationship() {

        assertThat(FrontendPickerFixtures.sourceOf(FrontendPickerFixtures.generate(FrontendPickerFixtures.SERVICE,
            FrontendPickerFixtures.filterableTeam(), false), FrontendPickerFixtures.CONTROLLER))
            .doesNotContain(SHOWN_WITH)
            .doesNotContain("shown-with");
    }
}
