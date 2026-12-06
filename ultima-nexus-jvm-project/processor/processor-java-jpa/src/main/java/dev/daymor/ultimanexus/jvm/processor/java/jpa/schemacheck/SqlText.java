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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Splits SQL text the way a statement's structure does, not the way its
 * characters fall: a separator inside parentheses — {@code numeric(19, 2)},
 * a generation expression — or inside a quoted literal or identifier does not
 * separate anything.
 *
 * {@snippet :
 *
 * List<String> clauses = SqlText.splitTopLevel("id bigint, amount numeric(19, 2)");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SqlText {

    /** The constraints that end a column's type in its definition. */
    private static final List<String> CONSTRAINT_KEYWORDS = List.of("not null", "null", "default", "generated",
        "primary key", "unique", "references", "check", "constraint", "collate");

    /** The statement separator. */
    private static final char STATEMENT_SEPARATOR = ';';

    /** The clause separator. */
    private static final char CLAUSE_SEPARATOR = ',';

    /** The quote of a literal. */
    private static final char LITERAL_QUOTE = '\'';

    /** The quote of an identifier. */
    private static final char IDENTIFIER_QUOTE = '"';

    /** The character opening a parenthesised group. */
    private static final char OPEN_PARENTHESIS = '(';

    /** The character closing a parenthesised group. */
    private static final char CLOSE_PARENTHESIS = ')';

    /** The separator of a qualified name. */
    private static final char QUALIFIER = '.';

    /** The result of a search that finds nothing. */
    private static final int NOT_FOUND = -1;

    private SqlText() {

        // Not instantiable
    }

    /**
     * Returns the statements of a script, trimmed, without the empty ones.
     *
     * @param  script the script, comments removed.
     * @return        its statements.
     */
    static List<String> statements(final String script) {

        return split(script, STATEMENT_SEPARATOR);
    }

    /**
     * Returns the clauses of a table body.
     *
     * @param  body the text between a table's parentheses.
     * @return      its clauses.
     */
    static List<String> splitTopLevel(final String body) {

        return split(body, CLAUSE_SEPARATOR);
    }

    /**
     * Returns the position of the parenthesis closing the one at
     * {@code open}.
     *
     * @param  text the text.
     * @param  open the position of the opening parenthesis, or a negative
     *              value when there is none.
     * @return      the closing position, or a negative value when the
     *              parenthesis is never closed.
     */
    static int closingParenthesis(final String text, final int open) {

        if (open < 0) {

            return NOT_FOUND;
        }
        final Scanner scanner = new Scanner();

        for (int i = open; i < text.length(); i++) {

            final char ch = text.charAt(i);
            scanner.accept(ch);

            if (ch == CLOSE_PARENTHESIS && scanner.atTopLevel()) {

                return i;
            }
        }
        return NOT_FOUND;
    }

    /**
     * Returns a possibly schema-qualified name without its schema.
     *
     * @param  name the name as written.
     * @return      its last part.
     */
    static String unqualified(final String name) {

        final String trimmed = name.trim();
        final Scanner scanner = new Scanner();
        int start = 0;

        for (int i = 0; i < trimmed.length(); i++) {

            final char ch = trimmed.charAt(i);
            scanner.accept(ch);

            if (ch == QUALIFIER && scanner.atTopLevel()) {

                start = i + 1;
            }
        }
        return trimmed.substring(start);
    }

    /**
     * Returns where the identifier opening a column definition ends.
     *
     * @param  clause the column definition.
     * @return        the position just past its name.
     */
    static int identifierEnd(final String clause) {

        if (!clause.isEmpty() && clause.charAt(0) == IDENTIFIER_QUOTE) {

            final int close = clause.indexOf(IDENTIFIER_QUOTE, 1);
            return close + 1;
        }

        for (int i = 0; i < clause.length(); i++) {

            if (Character.isWhitespace(clause.charAt(i))) {

                return i;
            }
        }
        return clause.length();
    }

    /**
     * Returns where the type of a column definition ends: at its first
     * constraint outside any parentheses.
     *
     * @param  definition the definition after the column name.
     * @return            the position just past the type.
     */
    static int typeEnd(final String definition) {

        final String lower = definition.toLowerCase(Locale.ROOT);
        final Scanner scanner = new Scanner();

        for (int i = 0; i < lower.length(); i++) {

            if (scanner.atTopLevel() && followsWhitespace(lower, i) && startsConstraint(lower, i)) {

                return i;
            }
            scanner.accept(lower.charAt(i));
        }
        return definition.length();
    }

    private static boolean followsWhitespace(final String text, final int position) {

        return position > 0 && Character.isWhitespace(text.charAt(position - 1));
    }

    private static boolean startsConstraint(final String lower, final int position) {

        for (final String keyword: CONSTRAINT_KEYWORDS) {

            final int end = position + keyword.length();

            if (lower.startsWith(keyword, position)
                && (end == lower.length() || !Character.isLetterOrDigit(lower.charAt(end)))) {

                return true;
            }
        }
        return false;
    }

    private static List<String> split(final String text, final char separator) {

        final List<String> parts = new ArrayList<>();
        final Scanner scanner = new Scanner();
        int start = 0;

        for (int i = 0; i < text.length(); i++) {

            final char ch = text.charAt(i);
            scanner.accept(ch);

            if (ch == separator && scanner.atTopLevel()) {

                addPart(parts, text.substring(start, i));
                start = i + 1;
            }
        }
        addPart(parts, text.substring(start));
        return parts;
    }

    private static void addPart(final List<String> parts, final String part) {

        final String trimmed = part.trim();

        if (!trimmed.isEmpty()) {

            parts.add(trimmed);
        }
    }

    /**
     * Tracks, character by character, whether the text read so far is inside
     * parentheses or a quoted literal or identifier.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class Scanner {

        /** The value of {@link #quote} while no quote is open. */
        private static final char NO_QUOTE = 0;

        /** How many parentheses are open. */
        private int depth;

        /** The quote currently open, or {@link #NO_QUOTE} when none is. */
        private char quote;

        /**
         * Reads the next character.
         *
         * @param ch the character.
         */
        void accept(final char ch) {

            if (quote == NO_QUOTE) {

                acceptUnquoted(ch);
            } else if (ch == quote) {

                quote = NO_QUOTE;
            }
        }

        private void acceptUnquoted(final char ch) {

            if (ch == LITERAL_QUOTE || ch == IDENTIFIER_QUOTE) {

                quote = ch;
            } else if (ch == OPEN_PARENTHESIS) {

                depth++;
            } else if (ch == CLOSE_PARENTHESIS) {

                depth = Math.max(0, depth - 1);
            }
        }

        /**
         * Returns whether the text read so far is outside every parenthesis
         * and quote.
         *
         * @return whether the scanner is at the top level.
         */
        boolean atTopLevel() {

            return depth == 0 && quote == 0;
        }
    }
}
