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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPickerSearch;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

/**
 * The choices a form's drop-down offers, as the model the shared form template renders.
 *
 * <p>
 * A row the viewer can no longer read stays what it was rather than being dropped by saving the form, so the current
 * value is offered, labelled by its identifier, when the choices do not hold it.
 * </p>
 *
 * {@snippet :
 *
 * List<Map<String, Object>> options = HtmxOptions.of(() -> List.of(new FrontendOption("ops", "Operations")), "ops");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HtmxOptions {

    /** The key a choice carries its submitted value under. */
    private static final String VALUE = "value";

    private HtmxOptions() {

        // Not instantiable
    }

    /**
     * Returns the choices to render, read now.
     *
     * @param  choices the field's choices, or {@code null} for a field typed as text.
     * @param  current the value the field starts on, empty when none.
     * @return         the choices, none for a field typed as text.
     */
    static List<Map<String, Object>> of(final @Nullable Supplier<List<FrontendOption>> choices, final String current) {

        if (choices == null) {

            return List.of();
        }
        final List<Map<String, Object>> options = new ArrayList<>();
        boolean present = current.isEmpty();

        for (final FrontendOption option: choices.get()) {

            present |= option.id().equals(current);
            options.add(entry(option, current));
        }

        if (!present) {

            options.add(entry(new FrontendOption(current, current), current));
        }
        return options;
    }

    /**
     * Returns the choices a searching drop-down opens with: the first page of rows, and the chosen row among them.
     *
     * @param  search  how the rows are found.
     * @param  current the value the field starts on, empty when none.
     * @return         the choices.
     */
    static List<Map<String, Object>> opening(final FrontendPickerSearch search, final String current) {

        return entries(search.opening(current), current);
    }

    /**
     * Returns the choices a search answers: the page of rows matching what was typed, and the chosen row, which
     * stays offered whatever was typed.
     *
     * @param  search  how the rows are found.
     * @param  term    what was typed.
     * @param  current the identifier of the row the field holds, empty when none.
     * @return         the choices.
     */
    static
        List<Map<String, Object>> matching(final FrontendPickerSearch search, final String term, final String current) {

        final List<FrontendOption> page = new ArrayList<>(search.matches().apply(term));

        if (!current.isEmpty() && page.stream().noneMatch(option -> option.id().equals(current))) {

            final FrontendOption kept = search.selected().apply(current);

            if (kept == null) {

                page.add(new FrontendOption(current, current));
            } else {

                page.add(kept);
            }
        }
        return entries(page, current);
    }

    /**
     * Builds the model for the options a searching drop-down is refilled with.
     *
     * @param  <M>               the entity model type.
     * @param  fields            the form's fields.
     * @param  name              the drop-down's field name.
     * @param  term              what the viewer typed.
     * @param  current           the identifier of the row the field holds, empty when none.
     * @return                   the Thymeleaf model.
     * @throws NotFoundException when the form has no searching drop-down of that name.
     */
    static <M> Map<String, Object> pickerModel(
        final List<HtmxField<M>> fields, final String name, final String term, final String current) {

        for (final HtmxField<M> field: fields) {

            final FrontendPickerSearch search = field.search();

            if (field.name().equals(name) && search != null && field.editable()) {

                return Map.of("options", matching(search, term, current));
            }
        }
        throw new NotFoundException("picker " + name);
    }

    private static List<Map<String, Object>> entries(final List<FrontendOption> options, final String current) {

        final List<Map<String, Object>> entries = new ArrayList<>(options.size());

        for (final FrontendOption option: options) {

            entries.add(entry(option, current));
        }
        return entries;
    }

    private static Map<String, Object> entry(final FrontendOption option, final String current) {

        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put(VALUE, option.id());
        entry.put("label", option.label());
        entry.put("selected", option.id().equals(current));
        return entry;
    }
}
