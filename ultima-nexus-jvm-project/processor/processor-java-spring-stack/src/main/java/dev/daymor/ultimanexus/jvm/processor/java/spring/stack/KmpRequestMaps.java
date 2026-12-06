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

/**
 * Renders the map-valued arguments of a generated multiplatform request.
 *
 * <p>
 * The path variables and query parameters of a {@code KmpClientRequest} are
 * both maps, but they are built differently: path variables are always present
 * and become a map literal, while query parameters are individually optional
 * and are therefore assembled as a list that drops its nulls before becoming a
 * map. Keeping both here leaves {@link KmpClientGenerator} to the shape of the
 * function rather than the punctuation inside it.
 * </p>
 *
 * {@snippet :
 *
 * KmpRequestMaps.append(body, "pathVariables", entries);
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
final class KmpRequestMaps {

    /** One level of indentation in the generated source. */
    private static final String INDENT = "    ";

    /** A closing parenthesis followed by a comma and a newline. */
    private static final String CLOSE_COMMA = "),\n";

    private KmpRequestMaps() {

        // Not instantiable
    }

    static void append(final StringBuilder body, final String name, final List<String> entries) {

        appendEntries(body, name, entries, "mapOf(", CLOSE_COMMA);
    }

    // Query parameters are optional one by one, so they are built as a list that drops its nulls
    // and only then becomes a map — a map literal would have to spell every absent parameter.
    static void appendOptional(final StringBuilder body, final String name, final List<String> entries) {

        // Each entry is itself a list of pairs — a scalar contributes at most one, a collection one
        // per element — so they are concatenated rather than collected into a map, which could hold
        // only one value per key.
        appendEntries(body, name, entries, "", ",\n", " + ");
    }

    private static void appendEntries(
        final StringBuilder body, final String name, final List<String> entries, final String opening,
        final String closing) {

        appendEntries(body, name, entries, opening, closing, ", ");
    }

    private static void appendEntries(
        final StringBuilder body, final String name, final List<String> entries, final String opening,
        final String closing, final String separator) {

        if (entries.isEmpty()) {

            return;
        }
        body.append(INDENT)
            .append(INDENT)
            .append(INDENT)
            .append(name)
            .append(" = ")
            .append(opening)
            .append(String.join(separator, entries))
            .append(closing);
    }
}
