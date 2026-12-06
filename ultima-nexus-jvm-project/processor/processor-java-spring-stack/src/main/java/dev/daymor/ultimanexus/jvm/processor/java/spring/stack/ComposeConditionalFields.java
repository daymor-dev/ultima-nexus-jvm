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
import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldPresentation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;

/**
 * Emits the Kotlin that makes a Compose form field appear only once the relationship it is shown with is chosen.
 *
 * <p>
 * A field declared {@code @UiField(shownWith = "album")} means something only within the chosen album, so the form
 * does not ask for it before one is chosen. Three places carry that rule, and they must agree: the screen draws the
 * input only while the relationship has a value and names the chosen row in the field's label; the form state does
 * not hold the form back on a field nobody can see, and sends nothing for it; and choosing no relationship clears the
 * field, so a value typed under one album is never sent without it.
 * </p>
 *
 * {@snippet :
 *
 * String input = ComposeConditionalFields.gate(field, ComposeConditionalFields.nameChosenRow(field, template));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ComposeConditionalFields {

    /** The indentation one nesting level adds. */
    private static final String NESTED = "    ";

    /** Opens the block drawing a conditional input, naming the chosen row for its label. */
    private static final String GATE_OPEN
        = """
                  if (form.{relation}.isNotBlank()) {
                      val {relation}Chosen = {relation}Options.options
                          .firstOrNull { option -> option.id == form.{relation} }?.label ?: form.{relation}
          """;

    /** Closes the block drawing a conditional input. */
    private static final String GATE_CLOSE = "        }\n";

    /** The relationship placeholder in the templates. */
    private static final String RELATION_KEY = "{relation}";

    /** Opens a Kotlin condition. */
    private static final String IF_OPEN = "if (";

    /** The initial capacity of the assignments clearing a relationship's dependents. */
    private static final int ARGUMENTS_CAPACITY = 80;

    /** The suffix of the label key a context label is translated under. */
    private static final String CONTEXT_KEY_SUFFIX = ".context";

    private ComposeConditionalFields() {

        // Not instantiable
    }

    /**
     * The label the form shows the field under: the context label naming the chosen row, or the plain one.
     *
     * @param  field the form field.
     * @return       the label.
     */
    static String formLabel(final FrontendFieldModel field) {

        if (hasContextLabel(field)) {

            return field.presentation().contextLabel();
        }
        return field.label();
    }

    /**
     * The bundle key the form's label is translated under.
     *
     * @param  entity the owning entity's simple name.
     * @param  field  the form field.
     * @return        the key; a context label has its own, since it reads differently from the column heading.
     */
    static String formLabelKey(final String entity, final FrontendFieldModel field) {

        final String key = TranslationTemplateWriter.fieldKey(entity, field.name());

        if (hasContextLabel(field)) {

            return key + CONTEXT_KEY_SUFFIX;
        }
        return key;
    }

    /**
     * Rewrites the input's label lookup so the translated context label names the chosen row.
     *
     * @param  field    the form field.
     * @param  input    the input's Kotlin, with its label lookup already filled in.
     * @param  labelKey the key the label is looked up under.
     * @return          the input, naming the chosen row where the label has a place for it.
     */
    static String nameChosenRow(final FrontendFieldModel field, final String input, final String labelKey) {

        if (!hasContextLabel(field)) {

            return input;
        }
        final String lookup = "uiText(\"" + labelKey + "\", \"" + formLabel(field) + "\")";
        return input.replace(lookup,
            lookup
                + ".replace(\""
                + FieldPresentation.CHOSEN_ROW
                + "\", "
                + field.presentation().shownWith()
                + "Chosen)");
    }

    /**
     * Draws the input only while the relationship it is shown with has a value.
     *
     * @param  field the form field.
     * @param  input the input's Kotlin.
     * @return       the input, gated when the field is conditional.
     */
    static String gate(final FrontendFieldModel field, final String input) {

        if (!field.presentation().conditional()) {

            return input;
        }
        final String nested = input.lines().map(line -> NESTED + line).collect(Collectors.joining("\n", "", "\n"));
        return GATE_OPEN.replace(RELATION_KEY, field.presentation().shownWith()) + nested + GATE_CLOSE;
    }

    /**
     * Makes a form-state check apply only while the field is shown.
     *
     * @param  field     the form field.
     * @param  condition the check's Kotlin condition, of the form {@code if (...)}.
     * @return           the condition, also requiring the relationship when the field is conditional.
     */
    static String whileShown(final FrontendFieldModel field, final String condition) {

        if (!field.presentation().conditional() || !condition.startsWith(IF_OPEN)) {

            return condition;
        }
        return IF_OPEN + field.presentation().shownWith() + ".isNotBlank() && " + condition.substring(IF_OPEN.length());
    }

    /**
     * Makes a parsed form value absent while the field is hidden, so a value typed under one relationship is not
     * sent without it.
     *
     * @param  field the form field.
     * @param  parse the value's Kotlin parse expression.
     * @return       the expression, absent while the field is hidden.
     */
    static String valueWhileShown(final FrontendFieldModel field, final String parse) {

        if (!field.presentation().conditional()) {

            return parse;
        }
        return IF_OPEN + field.presentation().shownWith() + ".isBlank()) null else " + parse;
    }

    /**
     * The extra form-state assignments choosing a relationship makes: each field shown with it is reset when the
     * relationship is cleared.
     *
     * @param  relation the relationship field being edited.
     * @param  fields   every editable field of the form.
     * @return          the Kotlin arguments to append to the form's {@code copy}, each starting with a comma.
     */
    static String clearedWith(final FrontendFieldModel relation, final List<FrontendFieldModel> fields) {

        final StringBuilder arguments = new StringBuilder(ARGUMENTS_CAPACITY);

        for (final FrontendFieldModel field: fields) {

            if (relation.name().equals(field.presentation().shownWith())) {

                arguments.append(", ")
                    .append(field.name())
                    .append(" = if (value.isBlank()) ")
                    .append(ComposeFieldKind.of(field).initialValue())
                    .append(" else it.form.")
                    .append(field.name());
            }
        }
        return arguments.toString();
    }

    private static boolean hasContextLabel(final FrontendFieldModel field) {

        return field.presentation().conditional() && !field.presentation().contextLabel().isEmpty();
    }
}
