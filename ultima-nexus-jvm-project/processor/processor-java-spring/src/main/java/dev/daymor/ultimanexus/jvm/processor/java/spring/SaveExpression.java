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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.ArrayList;
import java.util.List;

/**
 * A child's {@code @PreAuth(save = ...)} expression split into what is decided once per call and what needs each row.
 *
 * <p>
 * An ordered-children editor stores a whole list in one call, so the part of the expression that depends on the caller
 * alone (roles, authorities, the principal) is evaluated once and refuses before anything is written, while the part
 * that reads the child through {@code #body} (or any other variable or bean) is evaluated for every row. The
 * expression is split at its top-level {@code and} / {@code &&} only: an expression with a top-level {@code or}, or
 * without a top-level {@code and}, is one unit, and a unit is per row as soon as it names a variable or a bean, since
 * a check that may read the row must never be hoisted out of the per-row evaluation.
 * </p>
 *
 * {@snippet :
 *
 * SaveExpression split = SaveExpression.split("hasRole('EDITOR') and !#body.text.startsWith('Sealed')");
 *
 * String once = split.callerOnly();
 *
 * String perRow = split.perRow();
 * }
 *
 * @param  callerOnly the conjunction evaluated once per call, or empty.
 * @param  perRow     the conjunction evaluated for each row, or empty.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
record SaveExpression(String callerOnly, String perRow) {

    /** The conjunction joining the parts back. */
    private static final String AND = " and ";

    /** The quote delimiting a string literal of the expression. */
    private static final char QUOTE = '\'';

    /** The length reported for an {@code or}, which makes the whole expression one unit. */
    private static final int OR = -1;

    /** The length of the word {@code and}. */
    private static final int AND_WORD = 3;

    /** The length of {@code &&} and {@code ||}. */
    private static final int SYMBOL = 2;

    /**
     * Splits an expression.
     *
     * @param  expression the child's save expression.
     * @return            the two parts; either may be empty, never both for a non-blank expression.
     */
    static SaveExpression split(final String expression) {

        final List<String> caller = new ArrayList<>();
        final List<String> rows = new ArrayList<>();

        for (final String part: conjuncts(expression)) {

            if (part.indexOf('#') >= 0 || part.indexOf('@') >= 0) {

                rows.add(part);
            } else {

                caller.add(part);
            }
        }
        return new SaveExpression(String.join(AND, caller), String.join(AND, rows));
    }

    private static List<String> conjuncts(final String expression) {

        final List<int[]> operators = operators(masked(expression));
        final List<String> parts = new ArrayList<>();
        int start = 0;

        for (final int[] operator: operators) {

            if (operator[1] == OR) {

                return List.of(expression.trim());
            }
            parts.add(expression.substring(start, operator[0]).trim());
            start = operator[0] + operator[1];
        }
        parts.add(expression.substring(start).trim());
        return parts.stream().filter(part -> !part.isEmpty()).toList();
    }

    // The expression with every string literal blanked, so a keyword or a bracket inside one is never read.
    private static String masked(final String expression) {

        final char[] chars = expression.toCharArray();
        boolean quoted = false;

        for (int index = 0; index < chars.length; index++) {

            final boolean quote = chars[index] == QUOTE;

            if (quoted || quote) {

                chars[index] = '_';
                quoted = quoted != quote;
            }
        }
        return new String(chars);
    }

    // The position and length of each operator outside brackets: a length of OR marks an or.
    private static List<int[]> operators(final String masked) {

        final List<int[]> operators = new ArrayList<>();
        int depth = 0;

        for (int index = 0; index < masked.length(); index++) {

            depth += depthChange(masked.charAt(index));
            final int length = operatorAt(masked, index);

            if (depth == 0 && length != 0) {

                operators.add(new int[] {
                    index, length
                });
            }
        }
        return operators;
    }

    private static int depthChange(final char character) {

        int change = 0;

        if ("([{".indexOf(character) >= 0) {

            change = 1;
        } else if (")]}".indexOf(character) >= 0) {

            change = -1;
        }
        return change;
    }

    private static int operatorAt(final String masked, final int index) {

        int length = 0;

        if (masked.startsWith("&&", index)) {

            length = SYMBOL;
        } else if (masked.startsWith("||", index)) {

            length = OR;
        } else if (isWordAt(masked, index, "and")) {

            length = AND_WORD;
        } else if (isWordAt(masked, index, "or")) {

            length = OR;
        }
        return length;
    }

    private static boolean isWordAt(final String expression, final int index, final String word) {

        final int end = index + word.length();

        return expression.startsWith(word, index)
            && (index == 0 || !isNamePart(expression.charAt(index - 1)))
            && (end >= expression.length() || !Character.isJavaIdentifierPart(expression.charAt(end)));
    }

    // A name after a dot or a hash is a property or a variable, not an operator.
    private static boolean isNamePart(final char character) {

        return Character.isJavaIdentifierPart(character) || character == '.' || character == '#';
    }
}
