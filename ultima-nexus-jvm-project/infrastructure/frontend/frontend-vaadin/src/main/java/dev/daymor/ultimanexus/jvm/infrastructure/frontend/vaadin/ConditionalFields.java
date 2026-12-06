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
import java.util.Map;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

/**
 * Applies the rule that a field shown with a to-one relationship is there only while a row is chosen.
 *
 * <p>
 * Once hidden a field holds nothing, so a value typed under one relationship cannot follow the form to another or
 * to none, and a hidden field reports {@code null} as what it would submit.
 * </p>
 *
 * {@snippet :
 *
 * ConditionalFields.apply(fields, inputs, name -> true);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ConditionalFields {

    private ConditionalFields() {

        // Not instantiable
    }

    /**
     * Shows or hides every conditional field, as its relationship stands.
     *
     * @param <M>      the entity model type.
     * @param fields   the form's fields.
     * @param inputs   the form's inputs by field name.
     * @param writable whether the viewer may write a field, since a field the viewer may not write stays hidden.
     */
    static <M> void apply(
        final List<FrontendFormField<M>> fields, final Map<String, FormInput> inputs,
        final Predicate<String> writable) {

        for (final FrontendFormField<M> field: fields) {

            if (field.conditional()) {

                final FormInput input = inputs.get(field.name());
                final boolean shown = shown(field, inputs);
                input.visible(shown && writable.test(field.name()));

                if (!shown) {

                    input.show("");
                }
            }
        }
    }

    /**
     * Calls back whenever the relationship a field is shown with changes.
     *
     * @param <M>      the entity model type.
     * @param field    the field.
     * @param inputs   the form's inputs by field name.
     * @param listener what to run on a change.
     */
    static <M> void onRelationChange(
        final FrontendFormField<M> field, final Map<String, FormInput> inputs, final Runnable listener) {

        final FormInput relation = inputs.get(field.shownWith());

        if (relation != null) {

            relation.onChange(listener);
        }
    }

    /**
     * Returns what a field submits.
     *
     * @param  <M>    the entity model type.
     * @param  fields the form's fields.
     * @param  inputs the form's inputs by field name.
     * @param  name   the field's name.
     * @return        what is entered, or {@code null} while the field is hidden by its relationship.
     */
    static <M> @Nullable String valueOf(
        final List<FrontendFormField<M>> fields, final Map<String, FormInput> inputs, final String name) {

        final boolean hidden = fields.stream().anyMatch(field -> field.name().equals(name) && !shown(field, inputs));

        if (hidden) {

            return null;
        }
        return inputs.get(name).value();
    }

    private static <M> boolean shown(final FrontendFormField<M> field, final Map<String, FormInput> inputs) {

        if (!field.conditional()) {

            return true;
        }
        final FormInput relation = inputs.get(field.shownWith());
        return relation != null && !relation.value().isBlank();
    }
}
