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

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Renders the keyboard a generated input is typed on, and the imports it needs.
 *
 * <p>
 * A numeric field given the full text keyboard makes the user hunt for the
 * digits and lets them type characters the field parses to nothing. The keyboard
 * follows from what is being entered, so it is decided from the field's kind
 * rather than left to each screen.
 * </p>
 *
 * {@snippet :
 *
 * String options = ComposeKeyboards.optionsFor(field);
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeFieldKind
 * @since  0.9.0
 */
final class ComposeKeyboards {

    /** The imports a numeric input's keyboard needs. */
    private static final String IMPORTS = """
                                          import androidx.compose.foundation.text.KeyboardOptions
                                          import androidx.compose.ui.text.input.KeyboardType
                                          """;

    private ComposeKeyboards() {

        // Not instantiable
    }

    /**
     * Renders the {@code keyboardOptions} line for one input, or nothing when the
     * platform default is right.
     *
     * @param  field the frontend field.
     * @return       the template line, or an empty string.
     */
    static String optionsFor(final FrontendFieldModel field) {

        final String options = ComposeFieldKind.of(field).keyboardOptions(field);

        if (options.isEmpty()) {

            return "";
        }
        return "            keyboardOptions = " + options + ",\n";
    }

    /**
     * Renders the imports the file needs, or nothing when no field asks for a
     * keyboard.
     *
     * <p>
     * Conditional because an unused import fails a {@code -Werror} Kotlin build,
     * and most entities have no numeric field at all.
     * </p>
     *
     * @param  fields the entity's editable fields.
     * @return        the import lines, or an empty string.
     */
    static String importsFor(final List<FrontendFieldModel> fields) {

        for (final FrontendFieldModel field: fields) {

            if (!optionsFor(field).isEmpty()) {

                return IMPORTS;
            }
        }
        return "";
    }
}
