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

import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how a declared view shape narrows the generated views.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendViewModelShapeTest {

    /** A field name fixture. */
    private static final String TITLE = "title";

    /** A second field name fixture. */
    private static final String STATUS = "status";

    /** A third field name fixture. */
    private static final String BODY = "body";

    /** The route fixture. */
    private static final String ROUTE = "blog-posts";

    /** The declared type of every fixture field. */
    private static final TypeName STRING = ClassName.get(String.class);

    @Test
    void shouldShowEveryFieldWhenNoViewWasDeclared() {

        final FrontendViewModel view = model(FrontendViewShape.UNSTATED);

        assertThat(view.columnFields()).extracting(FrontendFieldModel::name).containsExactly(TITLE, STATUS, BODY);
        assertThat(view.detailFields()).extracting(FrontendFieldModel::name).containsExactly(TITLE, STATUS, BODY);
    }

    @Test
    void shouldNarrowTheListToTheDeclaredColumnsInTheDeclaredOrder() {

        final FrontendViewModel view
            = model(FrontendViewShape.of(List.of(STATUS, TITLE), List.of(), List.of(), 0, List.of()));

        assertThat(view.columnFields()).extracting(FrontendFieldModel::name).containsExactly(STATUS, TITLE);
    }

    @Test
    void shouldKeepEveryFieldAvailableToTheFormWhenTheListIsNarrowed() {

        final FrontendViewModel view = model(FrontendViewShape.of(List.of(TITLE), List.of(), List.of(), 0, List.of()));

        assertThat(view.fields()).as("the form still writes a field the list does not show")
            .extracting(FrontendFieldModel::name)
            .containsExactlyInAnyOrder(TITLE, STATUS, BODY);
    }

    @Test
    void shouldNarrowTheDetailViewIndependentlyOfTheList() {

        final FrontendViewModel view
            = model(FrontendViewShape.of(List.of(TITLE), List.of(), List.of(), 0, List.of(BODY)));

        assertThat(view.columnFields()).extracting(FrontendFieldModel::name).containsExactly(TITLE);
        assertThat(view.detailFields()).extracting(FrontendFieldModel::name).containsExactly(BODY);
    }

    @Test
    void shouldIgnoreAnUnknownColumnRatherThanEmitTheBrokenView() {

        final FrontendViewModel view
            = model(FrontendViewShape.of(List.of(TITLE, "misspelled"), List.of(), List.of(), 0, List.of()));

        assertThat(view.columnFields()).as("the compiler reports the typo; the emitter must not break on it")
            .extracting(FrontendFieldModel::name)
            .containsExactly(TITLE);
    }

    private static FrontendViewModel model(final FrontendViewShape shape) {

        final List<FrontendFieldModel> fields = List.of(field(TITLE, shape), field(STATUS, shape), field(BODY, shape));
        return new FrontendViewModel(ROUTE, fields, false, Set.of(FrontendViewModel.VAADIN), false, shape);
    }

    private static FrontendFieldModel field(final String name, final FrontendViewShape shape) {

        return new FrontendFieldModel(name, name, STRING, false, true, false,
            FrontendViewModel.FieldSurface.of(
                new FrontendViewModel.FieldListing(shape.sortable().contains(name), shape.filterable().contains(name)),
                FieldConstraints.none()));
    }
}
