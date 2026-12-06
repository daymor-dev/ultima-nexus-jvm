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
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAttachment;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the translation of an application's own entity words.
 *
 * <p>
 * The keys asserted here are the contract between two halves that never meet in
 * one file: the annotation processor writes a translation template, and these
 * lookups read it. A key that drifts on either side produces no error — the
 * declared label simply keeps showing — so the exact strings are the test.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxEntityTextTest {

    /** The entity whose words are translated. */
    private static final String ENTITY = "Track";

    /** A field whose name differs from its declared label. */
    private static final String FIELD = "releaseYear";

    /** The label the annotation declared for that field. */
    private static final String DECLARED_LABEL = "Release year";

    /** The key the field's label is translated under, as the processor's template writes it. */
    private static final String FIELD_KEY = "ultima-nexus.field.track.releaseyear";

    /** The translation an application supplied. */
    private static final String TRANSLATED_LABEL = "Année de sortie";

    /** The translation an application supplied for the entity itself. */
    private static final String TRANSLATED_ENTITY = "Morceau";

    /** A value accessor the tests do not exercise. */
    private static final Function<String, Object> VALUE = text -> text;

    private static UiTextResolver resolverOf(final Map<String, String> translations) {

        return translations::getOrDefault;
    }

    @Test
    void shouldTranslateTheEntityNameUnderItsOwnKey() {

        final UiTextResolver resolver = resolverOf(Map.of("ultima-nexus.entity.track", TRANSLATED_ENTITY));

        assertThat(HtmxEntityText.entity(resolver, ENTITY, ENTITY)).isEqualTo(TRANSLATED_ENTITY);
    }

    @Test
    void shouldFallBackToTheDeclaredNameWhenNothingIsTranslated() {

        assertThat(HtmxEntityText.entity(resolverOf(Map.of()), ENTITY, ENTITY)).isEqualTo(ENTITY);
    }

    // Keyed on the field's name, not its header. The two differ for any multi-word field, and the
    // processor's template writes the name — so keying on the header would look right on a
    // single-word field and silently never match on the rest.
    @Test
    void shouldTranslateTheColumnHeaderUnderTheFieldNameKey() {

        final UiTextResolver resolver = resolverOf(Map.of(FIELD_KEY, TRANSLATED_LABEL));
        final List<HtmxColumn<String>> declared = List.of(new HtmxColumn<>(FIELD, DECLARED_LABEL, VALUE));

        assertThat(HtmxEntityText.columns(resolver, ENTITY, declared)).singleElement()
            .extracting(HtmxColumn::header)
            .isEqualTo(TRANSLATED_LABEL);
    }

    @Test
    void shouldKeepTheFieldNameSoTheColumnStillIdentifiesItself() {

        final UiTextResolver resolver = resolverOf(Map.of(FIELD_KEY, TRANSLATED_LABEL));
        final List<HtmxColumn<String>> declared = List.of(new HtmxColumn<>(FIELD, DECLARED_LABEL, VALUE));

        assertThat(HtmxEntityText.columns(resolver, ENTITY, declared)).singleElement()
            .extracting(HtmxColumn::name)
            .isEqualTo(FIELD);
    }

    @Test
    void shouldLeaveTheColumnHeaderAloneWhenNothingIsTranslated() {

        final List<HtmxColumn<String>> declared = List.of(new HtmxColumn<>(FIELD, DECLARED_LABEL, VALUE));

        assertThat(HtmxEntityText.columns(resolverOf(Map.of()), ENTITY, declared)).singleElement()
            .extracting(HtmxColumn::header)
            .isEqualTo(DECLARED_LABEL);
    }

    @Test
    void shouldTranslateTheFormFieldLabelUnderTheSameKey() {

        final UiTextResolver resolver = resolverOf(Map.of(FIELD_KEY, TRANSLATED_LABEL));
        final List<HtmxField<String>> declared = List.of(new HtmxField<>(FIELD, DECLARED_LABEL, true, VALUE::apply));

        assertThat(HtmxEntityText.fields(resolver, ENTITY, declared)).singleElement()
            .extracting(HtmxField::label)
            .isEqualTo(TRANSLATED_LABEL);
    }

    // An attachment is labelled like a field of the same name, but its name is the route segment it is
    // posted to, so only the label may change.
    @Test
    void shouldTranslateAttachmentLabelAndKeepItsName() {

        final UiTextResolver resolver = resolverOf(Map.of(FIELD_KEY, TRANSLATED_LABEL));
        final List<UiAttachment> declared = List.of(new UiAttachment(FIELD, DECLARED_LABEL, List.of(), 0L));

        assertThat(HtmxEntityText.attachments(resolver, ENTITY, declared)).singleElement()
            .returns(FIELD, UiAttachment::name)
            .returns(TRANSLATED_LABEL, UiAttachment::label);
    }

    // A form field's name is what the input is submitted under, so a translation must never reach it.
    @Test
    void shouldNeverTranslateTheSubmittedFieldName() {

        final UiTextResolver resolver = resolverOf(Map.of(FIELD_KEY, TRANSLATED_LABEL));
        final List<HtmxField<String>> declared = List.of(new HtmxField<>(FIELD, DECLARED_LABEL, true, VALUE::apply));

        assertThat(HtmxEntityText.fields(resolver, ENTITY, declared)).singleElement()
            .extracting(HtmxField::name)
            .isEqualTo(FIELD);
    }

    @Test
    void shouldPreserveWhetherTheFieldIsEditable() {

        final List<HtmxField<String>> declared = List.of(new HtmxField<>(FIELD, DECLARED_LABEL, false, VALUE::apply));

        assertThat(HtmxEntityText.fields(resolverOf(Map.of()), ENTITY, declared)).singleElement()
            .extracting(HtmxField::editable)
            .isEqualTo(false);
    }
}
