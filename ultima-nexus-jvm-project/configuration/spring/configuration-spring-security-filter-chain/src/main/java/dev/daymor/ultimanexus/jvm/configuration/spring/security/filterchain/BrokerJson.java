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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.Locale;

/**
 * Writes the pieces of the broker's flat JSON documents: strings, escaped as
 * RFC 8259 §7 requires, and string members.
 *
 * <p>
 * Written directly rather than through the application's JSON library: the
 * security chain answers before any message converter is reached, the
 * application may use either of two serializers, and every broker document is
 * a flat object of strings, numbers and string arrays, so escaping is the
 * whole of the work.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FederatedTokenResponse
 * @see    FederatedConnectionsResponse
 * @since  0.9.0
 */
final class BrokerJson {

    /** Separates members and array elements. */
    static final char SEPARATOR = ',';

    /** Highest code point JSON requires to be escaped (RFC 8259 §7). */
    private static final char LAST_CONTROL = 0x1F;

    /** The escape written for a control character: four hexadecimal digits. */
    private static final String UNICODE_ESCAPE = "\\u%04x";

    /** Quotes a string. */
    private static final char QUOTE = '"';

    private BrokerJson() {

        // Not instantiable
    }

    /**
     * Appends one string member.
     *
     * @param json  The document being written.
     * @param name  The member's name.
     * @param value The member's value.
     */
    static void member(final StringBuilder json, final String name, final String value) {

        name(json, name);
        string(json, value);
    }

    /**
     * Appends a member's name and the colon that follows it.
     *
     * @param json The document being written.
     * @param name The member's name.
     */
    static void name(final StringBuilder json, final String name) {

        string(json, name);
        json.append(':');
    }

    /**
     * Appends a JSON string, escaped.
     *
     * @param json  The document being written.
     * @param value The text.
     */
    static void string(final StringBuilder json, final String value) {

        json.append(QUOTE);

        for (int index = 0; index < value.length(); index++) {

            final char character = value.charAt(index);

            switch (character) {

                case QUOTE -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                default -> escapeControl(json, character);
            }
        }
        json.append(QUOTE);
    }

    /**
     * Appends a character, escaped when JSON forbids it raw.
     *
     * @param json      The document being written.
     * @param character The character.
     */
    private static void escapeControl(final StringBuilder json, final char character) {

        if (character <= LAST_CONTROL) {

            json.append(String.format(Locale.ROOT, UNICODE_ESCAPE, (int) character));
        } else {

            json.append(character);
        }
    }
}
