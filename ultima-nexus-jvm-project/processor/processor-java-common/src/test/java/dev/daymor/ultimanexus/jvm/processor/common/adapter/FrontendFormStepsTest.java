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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how a declared wizard groups the generated form.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendFormStepsTest {

    /** A field name fixture. */
    private static final String TITLE = "title";

    /** A second field name fixture. */
    private static final String BODY = "body";

    /** A third field name fixture. */
    private static final String STATUS = "status";

    /** The route fixture. */
    private static final String ROUTE = "blog-posts";

    /** A step title fixture. */
    private static final String BASICS = "Basics";

    /** A second step title fixture. */
    private static final String PUBLISHING = "Publishing";

    /** The declared type of every fixture field. */
    private static final TypeName STRING = ClassName.get(String.class);

    @Test
    void shouldResolveToOneUnnamedStepWhenNoWizardWasDeclared() {

        final List<FrontendStep> steps = model(FrontendViewShape.UNSTATED).formSteps();

        assertThat(steps).as("one code path must serve the single-page and multi-step forms alike").hasSize(1);
        assertThat(steps.get(0).title()).isEmpty();
        assertThat(steps.get(0).fields()).containsExactly(TITLE, BODY, STATUS);
    }

    @Test
    void shouldGroupTheFieldsIntoTheDeclaredStepsInOrder() {

        final List<FrontendStep> steps = model(
            wizard(new FrontendStep(BASICS, List.of(TITLE, BODY)), new FrontendStep(PUBLISHING, List.of(STATUS))))
            .formSteps();

        assertThat(steps).hasSize(2);
        assertThat(steps.get(0).title()).isEqualTo(BASICS);
        assertThat(steps.get(0).fields()).containsExactly(TITLE, BODY);
        assertThat(steps.get(1).fields()).containsExactly(STATUS);
    }

    @Test
    void shouldAppendAnUngroupedFieldSoItIsNeverUnreachable() {

        final List<FrontendStep> steps = model(wizard(new FrontendStep(BASICS, List.of(TITLE)))).formSteps();

        assertThat(steps).as("adding a field to an entity must never silently drop it from the form").hasSize(2);
        assertThat(steps.get(1).title()).isEmpty();
        assertThat(steps.get(1).fields()).containsExactly(BODY, STATUS);
    }

    @Test
    void shouldAddNoTrailingStepWhenEveryFieldIsGrouped() {

        final List<FrontendStep> steps
            = model(wizard(new FrontendStep(BASICS, List.of(TITLE, BODY, STATUS)))).formSteps();

        assertThat(steps).hasSize(1);
    }

    @Test
    void shouldDropTheStepFieldThatNamesNoEditableField() {

        final List<FrontendStep> steps
            = model(wizard(new FrontendStep(BASICS, List.of(TITLE, "misspelled")))).formSteps();

        assertThat(steps.get(0).fields()).as("the compiler reports the typo; the emitter must not break on it")
            .containsExactly(TITLE);
    }

    private static FrontendViewShape wizard(final FrontendStep... steps) {

        return new FrontendViewShape(List.of(), List.of(), List.of(), 0, List.of(), List.of(steps),
            FrontendViewShape.TABLE_LAYOUT);
    }

    private static FrontendViewModel model(final FrontendViewShape shape) {

        final List<FrontendFieldModel> fields = List.of(field(TITLE), field(BODY), field(STATUS));
        return new FrontendViewModel(ROUTE, fields, false, Set.of(FrontendViewModel.COMPOSE), false, shape);
    }

    private static FrontendFieldModel field(final String name) {

        return FrontendFieldModel.of(name, name, STRING, false, true, false);
    }
}
