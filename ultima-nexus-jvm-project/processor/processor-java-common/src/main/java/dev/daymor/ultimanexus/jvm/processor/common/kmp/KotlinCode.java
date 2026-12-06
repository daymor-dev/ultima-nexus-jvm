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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

/**
 * Tells the code of a Kotlin source apart from its comments and string literals.
 *
 * <p>
 * The import organizer rewrites qualified type names, and a name inside a comment or a string is text, not a
 * reference: rewriting it would change a message or a document rather than the code. This is the minimal lexer that
 * draws the line — line and nested block comments, quoted and raw strings, character literals, and the {@code ${}}
 * templates inside strings, whose own strings are skipped as well.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    KotlinImportOrganizer
 * @since  0.9.0
 */
final class KotlinCode {

    /** Opens a line comment. */
    private static final String LINE_COMMENT = "//";

    /** Opens a block comment. */
    private static final String BLOCK_COMMENT_START = "/*";

    /** Closes a block comment. */
    private static final String BLOCK_COMMENT_END = "*/";

    /** Opens and closes a raw string. */
    private static final String RAW_QUOTE = "\"\"\"";

    /** Opens a template expression inside a string. */
    private static final String TEMPLATE_START = "${";

    /** Opens a string literal. */
    private static final char QUOTE = '"';

    /** Opens a character literal. */
    private static final char APOSTROPHE = '\'';

    /** Opens a block inside a template expression. */
    private static final char OPEN_BRACE = '{';

    /** Closes a block, or the template expression itself. */
    private static final char CLOSE_BRACE = '}';

    /** Escapes the character after it inside a quoted literal. */
    private static final char ESCAPE = '\\';

    private KotlinCode() {

        // Not instantiable
    }

    /**
     * Marks which characters of a source are code.
     *
     * @param  text the source.
     * @return      one flag per character: {@code true} for code, {@code false} inside a comment or a literal.
     */
    static boolean[] mask(final String text) {

        final boolean[] code = new boolean[text.length()];
        int index = 0;

        while (index < text.length()) {

            final int skipped = skipLiteralOrComment(text, index);

            if (skipped == index) {

                code[index] = true;
                index++;
            } else {

                index = skipped;
            }
        }

        return code;
    }

    /**
     * The index just past the comment or literal starting at a position, or the position itself when none starts
     * there.
     *
     * @param  text the source.
     * @param  at   the position.
     * @return      where code resumes.
     */
    private static int skipLiteralOrComment(final String text, final int at) {

        final char current = text.charAt(at);
        final int end;

        if (text.startsWith(LINE_COMMENT, at)) {

            end = endOfLine(text, at);
        } else if (text.startsWith(BLOCK_COMMENT_START, at)) {

            end = endOfBlockComment(text, at);
        } else if (text.startsWith(RAW_QUOTE, at)) {

            end = endOfRawString(text, at);
        } else if (current == QUOTE || current == APOSTROPHE) {

            end = endOfQuoted(text, at, current);
        } else {

            end = at;
        }
        return end;
    }

    private static int endOfLine(final String text, final int at) {

        final int newline = text.indexOf('\n', at);

        if (newline < 0) {

            return text.length();
        }
        return newline;
    }

    // Kotlin block comments nest, so the first closing marker does not always end the comment.
    private static int endOfBlockComment(final String text, final int at) {

        int depth = 0;
        int index = at;

        while (index < text.length()) {

            if (text.startsWith(BLOCK_COMMENT_START, index)) {

                depth++;
                index += BLOCK_COMMENT_START.length();
            } else if (text.startsWith(BLOCK_COMMENT_END, index)) {

                depth--;
                index += BLOCK_COMMENT_END.length();

                if (depth == 0) {

                    return index;
                }
            } else {

                index++;
            }
        }
        return text.length();
    }

    private static int endOfRawString(final String text, final int at) {

        final int close = text.indexOf(RAW_QUOTE, at + RAW_QUOTE.length());

        if (close < 0) {

            return text.length();
        }
        int end = close + RAW_QUOTE.length();

        // A raw string may end with quotes of its own: """a""""" closes on the last three.
        while (end < text.length() && text.charAt(end) == '"') {

            end++;
        }
        return end;
    }

    private static int endOfQuoted(final String text, final int at, final char quote) {

        int index = at + 1;

        while (index < text.length()) {

            final char current = text.charAt(index);

            if (current == ESCAPE) {

                index += 2;
            } else if (current == quote || current == '\n') {

                return index + 1;
            } else if (text.startsWith(TEMPLATE_START, index)) {

                index = endOfTemplate(text, index + TEMPLATE_START.length());
            } else {

                index++;
            }
        }
        return text.length();
    }

    // A template holds code, and that code may hold strings with braces of their own.
    private static int endOfTemplate(final String text, final int at) {

        int depth = 1;
        int index = at;

        while (index < text.length()) {

            final int skipped = skipLiteralOrComment(text, index);

            if (skipped == index && text.charAt(index) == OPEN_BRACE) {

                depth++;
                index++;
            } else if (skipped == index && text.charAt(index) == CLOSE_BRACE) {

                depth--;
                index++;

                if (depth == 0) {

                    return index;
                }
            } else {

                index = Math.max(skipped, index + 1);
            }
        }
        return text.length();
    }
}
