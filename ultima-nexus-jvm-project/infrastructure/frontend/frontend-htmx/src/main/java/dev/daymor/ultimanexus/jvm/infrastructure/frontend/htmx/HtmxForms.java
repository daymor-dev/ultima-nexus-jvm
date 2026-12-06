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
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPickerSearch;

/**
 * Builds the models of the shared form fragment and of the two fragments the form asks the server for: the choices
 * of a searching drop-down, and the fields shown with a relationship.
 *
 * <p>
 * Kept apart from {@link HtmxViewSupport}, which delegates to it, so the form's behaviour is read in one place.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, Object> model = HtmxForms.formModel("Tickets", "/tickets", "/tickets", fields, null);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HtmxForms {

    /** The key a field's choices are carried under. */
    private static final String OPTIONS_KEY = "options";

    /** The key carrying the path that fetches the fields shown with a relationship. */
    private static final String DEPENDENTS_PATH_KEY = "dependentsPath";

    /** The key carrying the selector of the inputs sent along with that request. */
    private static final String DEPENDENTS_INCLUDE_KEY = "dependentsInclude";

    private HtmxForms() {

        // Not instantiable
    }

    static <M> Map<String, Object> formModel(
        final String title, final String basePath, final String action, final List<HtmxField<M>> fields,
        final @Nullable M existing) {

        final List<Map<String, Object>> inputs = new ArrayList<>();

        for (final HtmxField<M> field: fields) {

            inputs.add(inputOf(field, currentValue(field, existing), basePath, fields,
                field.conditional() && relationValue(field, existing, fields).isEmpty(), false));
        }
        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(HtmxViewSupport.TITLE_KEY, title);
        model.put(HtmxViewSupport.BASE_PATH_KEY, basePath);
        model.put(HtmxViewSupport.ACTION_KEY, action);
        model.put("fields", inputs);
        return model;
    }

    static <M> Map<String, Object> dependentsModel(
        final String basePath, final List<HtmxField<M>> fields, final String relation,
        final Map<String, String> submitted) {

        final boolean chosen = !submitted.getOrDefault(relation, "").isBlank();
        final List<Map<String, Object>> dependents = new ArrayList<>();

        for (final HtmxField<M> field: fields) {

            if (field.editable() && field.shownWith().equals(relation)) {

                dependents
                    .add(inputOf(field, submitted.getOrDefault(field.name(), ""), basePath, fields, !chosen, true));
            }
        }
        return Map.of("dependents", dependents);
    }

    private static <M> Map<String, Object> inputOf(
        final HtmxField<M> field, final String current, final String basePath, final List<HtmxField<M>> fields,
        final boolean hidden, final boolean replacement) {

        final Map<String, Object> input = new LinkedHashMap<>();
        input.put("name", field.name());
        input.put("label", field.label());
        input.put("editable", field.editable());
        input.put("value", current);

        input.put("required", field.required());
        input.put("picker", field.options() != null);
        final FrontendPickerSearch search = field.search();
        input.put("search", search != null);
        input.put("searchPath", basePath + HtmxViewSupport.PICKER_SEGMENT + field.name());

        if (search == null) {

            input.put(OPTIONS_KEY, HtmxOptions.of(field.options(), current));
        } else {

            input.put(OPTIONS_KEY, HtmxOptions.opening(search, current));
        }
        input.put("hidden", hidden);
        input.put("oob", replacement);
        addDependents(input, field, basePath, fields);
        return input;
    }

    // The relationship's own input asks the server for the fields shown with it whenever its value changes, and sends
    // along what the viewer has already entered in them so a replacement keeps it.
    private static <M> void addDependents(
        final Map<String, Object> input, final HtmxField<M> field, final String basePath,
        final List<HtmxField<M>> fields) {

        final List<String> dependents = fields.stream()
            .filter(other -> other.editable() && other.shownWith().equals(field.name()))
            .map(HtmxField::name)
            .toList();

        input.put(DEPENDENTS_PATH_KEY, null);
        input.put(DEPENDENTS_INCLUDE_KEY, null);

        if (dependents.isEmpty()) {

            return;
        }
        input.put(DEPENDENTS_PATH_KEY, basePath + HtmxViewSupport.SHOWN_WITH_SEGMENT + field.name());
        input.put(DEPENDENTS_INCLUDE_KEY, dependents.stream().map(name -> "#" + name).collect(Collectors.joining(",")));
    }

    private static <
        M> String relationValue(final HtmxField<M> field, final @Nullable M existing, final List<HtmxField<M>> fields) {

        return fields.stream()
            .filter(other -> other.name().equals(field.shownWith()))
            .findFirst()
            .map(relation -> currentValue(relation, existing))
            .orElse("");
    }

    private static <M> String currentValue(final HtmxField<M> field, final @Nullable M existing) {

        if (existing == null) {

            return "";
        }
        return render(field.value().apply(existing));
    }

    private static String render(final @Nullable Object value) {

        if (value == null) {

            return "";
        }
        return value.toString();
    }
}
