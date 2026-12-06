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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The clause list of one migration-lock line: the clauses a table's creation or alteration holds, separated by
 * commas, each the element's definition in the generated SQL.
 *
 * <p>
 * A definition may itself hold commas — {@code numeric(19, 2)}, {@code UNIQUE (a, b)}, a check comparing with
 * {@code 'a, b'} — so the list separates clauses only at the commas outside parentheses and quotes.
 * </p>
 *
 * {@snippet :
 *
 * List<String> clauses = LockClauses.split("id uuid not null, price numeric(19, 2), PRIMARY KEY (id)");
 *
 * String line = LockClauses.join(clauses);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LockClauses {

    /** Separates the clauses of one lock line. */
    static final String CLAUSE_SEPARATOR = ", ";

    /** Separates two clauses outside parentheses and quotes. */
    private static final char SEPARATOR = ',';

    /** Opens a nested group, inside which a separator separates nothing. */
    private static final char OPEN = '(';

    /** Closes a nested group. */
    private static final char CLOSE = ')';

    /** The characters opening a quoted literal or identifier, inside which nothing is structure. */
    private static final String QUOTES = "'\"";

    /** The state of being outside any quote. */
    private static final char NO_QUOTE = 0;

    private LockClauses() {

        // Not instantiable
    }

    /**
     * Joins clauses into a lock line's clause list.
     *
     * @param  clauses the clauses.
     * @return         the clause list.
     */
    static String join(final List<String> clauses) {

        return String.join(CLAUSE_SEPARATOR, clauses);
    }

    /**
     * Splits a lock line's clause list, at the separators outside parentheses and quotes.
     *
     * @param  text the clauses, as the lock records them.
     * @return      each clause, in order; empty for blank text.
     */
    static List<String> split(final String text) {

        final List<String> clauses = new ArrayList<>();
        int start = 0;
        int depth = 0;
        char quote = NO_QUOTE;

        for (int i = 0; i < text.length(); i++) {

            final char current = text.charAt(i);
            final boolean quoted = quote != NO_QUOTE;
            quote = quoteAfter(quote, current);

            if (!quoted) {

                depth += nesting(current);
            }

            if (!quoted && current == SEPARATOR && depth == 0) {

                addClause(clauses, text.substring(start, i));
                start = i + 1;
            }
        }
        addClause(clauses, text.substring(start));
        return Collections.unmodifiableList(clauses);
    }

    /**
     * The first word of a definition: a quoted identifier up to its closing quote, whatever it contains, or the
     * text up to the first whitespace.
     *
     * @param  text the definition, without leading whitespace.
     * @return      the first word, quotes included.
     */
    static String firstWord(final String text) {

        if (!text.isEmpty() && QUOTES.indexOf(text.charAt(0)) >= 0) {

            final int closing = text.indexOf(text.charAt(0), 1);

            if (closing > 0) {

                return text.substring(0, closing + 1);
            }
        }
        int end = 0;

        while (end < text.length() && !Character.isWhitespace(text.charAt(end))) {

            end++;
        }
        return text.substring(0, end);
    }

    private static char quoteAfter(final char quote, final char current) {

        if (quote == NO_QUOTE && QUOTES.indexOf(current) >= 0) {

            return current;
        }

        if (quote == current) {

            return NO_QUOTE;
        }
        return quote;
    }

    private static int nesting(final char current) {

        return switch (current) {

            case OPEN -> 1;
            case CLOSE -> -1;
            default -> 0;
        };
    }

    private static void addClause(final List<String> clauses, final String clause) {

        final String text = TableShape.normalized(clause);

        if (!text.isEmpty()) {

            clauses.add(text);
        }
    }
}
