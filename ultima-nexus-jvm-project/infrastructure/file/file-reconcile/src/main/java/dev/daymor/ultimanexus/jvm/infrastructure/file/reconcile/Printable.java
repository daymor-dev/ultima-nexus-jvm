/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

/**
 * Makes text safe to print on a terminal and to put in a JSON string.
 *
 * <p>
 * A stored key is whatever an uploader's file name made it, so it may carry a newline that forges a report line, or
 * an escape sequence that rewrites a terminal. Control characters are therefore never printed as themselves.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class Printable {

    /** The first printable ASCII character. */
    private static final int FIRST_PRINTABLE = 0x20;

    /** The delete character. */
    private static final int DELETE = 0x7f;

    /** The last C1 control character. */
    private static final int LAST_C1 = 0x9f;

    /** The format of an escaped character. */
    private static final String ESCAPE_FORMAT = "\\u%04x";

    private Printable() {

    }

    /**
     * Escapes every control character as {@code \}{@code uXXXX} and keeps the rest.
     *
     * @param  text the text.
     * @return      the text, safe to print on one line.
     */
    static String line(final String text) {

        final StringBuilder escaped = new StringBuilder(text.length());

        text.chars().forEach(ch -> {

            if (control(ch)) {

                escaped.append(escape(ch));
            } else {

                escaped.append((char) ch);
            }
        });
        return escaped.toString();
    }

    /**
     * Quotes text as a JSON string.
     *
     * @param  text the text, or {@code null}.
     * @return      the JSON literal: {@code null} for {@code null}, otherwise the quoted and escaped string.
     */
    static String json(final String text) {

        if (text == null) {

            return "null";
        }
        final StringBuilder quoted = new StringBuilder(text.length() + 2).append('"');

        text.chars().forEach(ch -> {

            switch (ch) {

                case '"' -> quoted.append("\\\"");
                case '\\' -> quoted.append("\\\\");
                default -> {

                    if (control(ch)) {

                        quoted.append(escape(ch));
                    } else {

                        quoted.append((char) ch);
                    }
                }
            }
        });
        return quoted.append('"').toString();
    }

    private static String escape(final int ch) {

        return String.format(ESCAPE_FORMAT, ch);
    }

    private static boolean control(final int ch) {

        return ch < FIRST_PRINTABLE || ch >= DELETE && ch <= LAST_C1 || ch == ' ' || ch == ' ';
    }
}
