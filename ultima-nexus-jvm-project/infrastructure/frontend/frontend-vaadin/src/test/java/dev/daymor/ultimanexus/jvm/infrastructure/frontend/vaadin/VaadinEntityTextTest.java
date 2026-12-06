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

import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the translation of an application's own entity words on Vaadin.
 *
 * <p>
 * Exercised with no Vaadin service bound, which is the path that matters most:
 * every one of these words has to keep rendering when nothing is translated, and
 * that is also what a view outside a session sees. The translated path is covered
 * where a service exists — here the contract is "never lose the declared label,
 * and never translate an identifier".
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VaadinEntityTextTest {

    /** The entity whose words are translated. */
    private static final String ENTITY = "Track";

    /** A field whose name differs from its declared label. */
    private static final String FIELD = "releaseYear";

    /** The label the annotation declared for that field. */
    private static final String DECLARED_LABEL = "Release year";

    /** A value accessor the tests do not exercise. */
    private static final Function<String, Object> VALUE = text -> text;

    @Test
    void shouldFallBackToTheDeclaredEntityNameWhenNothingIsTranslated() {

        assertThat(VaadinEntityText.entity(ENTITY, ENTITY)).isEqualTo(ENTITY);
    }

    @Test
    void shouldFallBackToTheDeclaredColumnHeaderWhenNothingIsTranslated() {

        final List<FrontendColumn<String>> declared = List.of(new FrontendColumn<>(FIELD, DECLARED_LABEL, VALUE));

        assertThat(VaadinEntityText.columns(ENTITY, declared)).singleElement()
            .extracting(FrontendColumn::header)
            .isEqualTo(DECLARED_LABEL);
    }

    // The name identifies the column to the grid, so a translation must never reach it.
    @Test
    void shouldKeepTheColumnFieldNameUntranslated() {

        final List<FrontendColumn<String>> declared = List.of(new FrontendColumn<>(FIELD, DECLARED_LABEL, VALUE));

        assertThat(VaadinEntityText.columns(ENTITY, declared)).singleElement()
            .extracting(FrontendColumn::name)
            .isEqualTo(FIELD);
    }

    @Test
    void shouldFallBackToTheDeclaredFieldLabelWhenNothingIsTranslated() {

        final List<FrontendFormField<String>> declared
            = List.of(new FrontendFormField<>(FIELD, DECLARED_LABEL, true, VALUE::apply));

        assertThat(VaadinEntityText.fields(ENTITY, declared)).singleElement()
            .extracting(FrontendFormField::label)
            .isEqualTo(DECLARED_LABEL);
    }

    // The form field's name is what the value is bound under, so it must survive untouched.
    @Test
    void shouldKeepTheFormFieldNameUntranslated() {

        final List<FrontendFormField<String>> declared
            = List.of(new FrontendFormField<>(FIELD, DECLARED_LABEL, true, VALUE::apply));

        assertThat(VaadinEntityText.fields(ENTITY, declared)).singleElement()
            .extracting(FrontendFormField::name)
            .isEqualTo(FIELD);
    }

    @Test
    void shouldPreserveWhetherTheFieldIsEditable() {

        final List<FrontendFormField<String>> declared
            = List.of(new FrontendFormField<>(FIELD, DECLARED_LABEL, false, VALUE::apply));

        assertThat(VaadinEntityText.fields(ENTITY, declared)).singleElement()
            .extracting(FrontendFormField::editable)
            .isEqualTo(false);
    }
}
