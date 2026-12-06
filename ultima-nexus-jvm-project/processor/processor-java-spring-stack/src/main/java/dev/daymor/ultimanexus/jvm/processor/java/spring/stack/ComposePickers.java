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

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Renders the relationship pickers a generated form needs, and the imports and options they read.
 *
 * <p>
 * A to-one relationship cannot be entered as text: the value is another record's identity, so the
 * control is a choice between the records that exist. The options come from the related entity's own
 * client, which is what lets the picker show names while the form submits ids.
 * </p>
 *
 * {@snippet :
 *
 * String imports = ComposePickers.importsFor(view.editableFields());
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeFieldKind
 * @since  0.9.0
 */
final class ComposePickers {

    /** The field placeholder every picker fragment carries. */
    private static final String FIELD_KEY = "{field}";

    /** The capitalised-field placeholder the loader names carry. */
    private static final String CAPITALIZED_KEY = "{capitalized}";

    /** The imports a dropdown and its local expansion state need. */
    private static final String IMPORTS = """
                                          import androidx.compose.material3.DropdownMenuItem
                                          import androidx.compose.material3.ExposedDropdownMenu
                                          import androidx.compose.material3.ExposedDropdownMenuAnchorType
                                          import androidx.compose.material3.ExposedDropdownMenuBox
                                          import androidx.compose.material3.ExposedDropdownMenuDefaults
                                          import androidx.compose.material3.LinearProgressIndicator
                                          import androidx.compose.runtime.mutableStateOf
                                          import androidx.compose.runtime.remember
                                          import androidx.compose.runtime.setValue
                                          """;

    /** One options list per picker, read from the related entity's state. */
    private static final String OPTIONS_TEMPLATE = "    val {field}Options by state.{field}Options.collectAsState()\n";

    /**
     * Loads a picker's options when the form enters composition.
     *
     * <p>
     * Keyed on the state holder rather than on {@code Unit}, so a form handed a different holder loads
     * that holder's options instead of keeping the previous one's. Loading on every entry, not once per
     * holder, is deliberate: a record created elsewhere since the form was last open is then offered.
     * </p>
     */
    private static final String LOAD_EFFECT_TEMPLATE
        = "\n    LaunchedEffect(state) { state.load{capitalized}Options() }\n";

    /**
     * The picker option type every generated picker selects from.
     *
     * <p>
     * An id and a label, because those are the only two things a picker needs and the only two the
     * framework can know: which property of the related entity reads as its name is the consumer's
     * decision, and a framework guessing it would be wrong on most entities.
     * </p>
     */
    private static final String OPTION_PARAMETER_TEMPLATE
        = "    private val {field}OptionsSource: suspend () -> List<PickerOption> = { emptyList() },\n";

    /**
     * One exposed flow per picker, loaded on demand.
     *
     * <p>
     * The loading itself is the runtime's {@code PickerOptionsLoader}, not generated code: it is where
     * a failed load becomes state rather than an exception escaping into the holder's scope, and that
     * rule is written and tested once instead of once per relationship.
     * </p>
     *
     * <p>
     * Indented for its place in the generated class body rather than left to a text block's own
     * stripping: the fragment is substituted into a placeholder that already sits at column zero, so
     * a relatively-indented block lands with the enclosing template's indentation added to its own.
     * </p>
     */
    private static final String OPTION_FLOW_TEMPLATE
        = "\n    private val {field}OptionsLoader = PickerOptionsLoader({field}OptionsSource, scope)\n"
            + "\n    public val {field}Options: StateFlow<PickerOptions> = {field}OptionsLoader.state\n"
            + "\n    public fun load{capitalized}Options() {\n"
            + "        {field}OptionsLoader.load()\n"
            + "    }\n";

    private ComposePickers() {

        // Not instantiable
    }

    /**
     * Whether any editable field is entered through a picker.
     *
     * @param  fields the entity's editable fields.
     * @return        whether a picker is rendered.
     */
    static boolean anyPicker(final List<FrontendFieldModel> fields) {

        return fields.stream().anyMatch(field -> ComposeFieldKind.of(field) == ComposeFieldKind.PICKER);
    }

    /**
     * Renders the imports the file needs, or nothing when no field is a picker.
     *
     * <p>
     * Conditional because an unused import fails a {@code -Werror} Kotlin build, and most entities
     * declare no to-one relationship on their form at all.
     * </p>
     *
     * @param  fields the entity's editable fields.
     * @return        the import lines, or an empty string.
     */
    static String importsFor(final List<FrontendFieldModel> fields) {

        if (!anyPicker(fields)) {

            return "";
        }

        return IMPORTS;
    }

    /**
     * Renders the options each picker reads, one line per picker field, followed by the effects that
     * load them.
     *
     * <p>
     * The form loads its own options because nothing else knows when it is shown: a picker whose
     * options were left to the caller to load rendered an empty dropdown whenever the caller did not.
     * </p>
     *
     * @param  fields the entity's editable fields.
     * @return        the option and effect lines, or an empty string.
     */
    static String optionsFor(final List<FrontendFieldModel> fields) {

        final StringBuilder lines = new StringBuilder(160);

        for (final FrontendFieldModel field: pickerFields(fields)) {

            lines.append(OPTIONS_TEMPLATE.replace(FIELD_KEY, field.name()));
        }

        for (final FrontendFieldModel field: pickerFields(fields)) {

            lines.append(LOAD_EFFECT_TEMPLATE.replace(CAPITALIZED_KEY, NamingConventions.capitalize(field.name())));
        }

        return lines.toString();
    }

    /**
     * The fields entered through a picker, in declaration order.
     *
     * @param  fields the entity's editable fields.
     * @return        the picker fields.
     */
    static List<FrontendFieldModel> pickerFields(final List<FrontendFieldModel> fields) {

        return fields.stream().filter(field -> ComposeFieldKind.of(field) == ComposeFieldKind.PICKER).toList();
    }

    /**
     * Renders the constructor parameters the pickers read their options from.
     *
     * <p>
     * Defaulted to an empty list rather than required, because the state holder is constructed by
     * consumer code this generator does not own: a required parameter would stop every existing
     * scaffold compiling the moment an entity gained a relationship on its form.
     * </p>
     *
     * @param  fields the entity's editable fields.
     * @return        the parameter lines, or an empty string.
     */
    static String parametersFor(final List<FrontendFieldModel> fields) {

        final List<String> lines = new ArrayList<>();

        for (final FrontendFieldModel field: pickerFields(fields)) {

            lines.add(OPTION_PARAMETER_TEMPLATE.replace(FIELD_KEY, field.name()));
        }

        return String.join("", lines);
    }

    /**
     * Renders the flows and loaders each picker exposes.
     *
     * @param  fields the entity's editable fields.
     * @return        the member lines, or an empty string.
     */
    static String flowsFor(final List<FrontendFieldModel> fields) {

        final List<String> members = new ArrayList<>();

        for (final FrontendFieldModel field: pickerFields(fields)) {

            members.add(OPTION_FLOW_TEMPLATE.replace(CAPITALIZED_KEY, NamingConventions.capitalize(field.name()))
                .replace(FIELD_KEY, field.name()));
        }

        return String.join("", members);
    }
}
