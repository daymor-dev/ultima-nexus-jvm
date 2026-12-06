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

package dev.daymor.ultimanexus.jvm.processor.common.javadoc;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Converts Javadoc-flavoured text into plain text suitable for
 * embedding in generated artefacts (OpenAPI descriptions, test
 * Javadoc, log message hints).
 *
 * <p>
 * Strips the standard inline tags (link, code, literal, value,
 * linkplain, index), removes common formatting HTML tags
 * (paragraph, line break, code, emphasis, ...), and decodes the
 * five XML entities. Unknown inline tags are reduced to their
 * body so no information is silently lost.
 * </p>
 *
 * {@snippet :
 *
 * String plain = JavadocText.toPlainText("Use {@link Foo#bar} for the lookup.");
 * // -> "Use Foo.bar for the lookup."
 * }
 *
 * @author Malcolm Rozé
 * @see    JavadocBlock#plainSummary()
 * @since  0.9.0
 */
public final class JavadocText {

    /** Matches any inline {&#64;tag body} construct. */
    private static final Pattern INLINE_TAG_PATTERN = Pattern.compile("\\{@(\\w+)([^}]*)}");

    /** Matches any HTML tag (open, close, or self-closing). */
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<(/?)([a-zA-Z][a-zA-Z0-9]*)(\\s[^>]*)?/?>");

    /** Matches HTML/XML entities including numeric forms. */
    private static final Pattern ENTITY_PATTERN = Pattern.compile("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);");

    /** Collapses runs of horizontal whitespace into a single space. */
    private static final Pattern HORIZONTAL_WHITESPACE = Pattern.compile("[ \\t]+");

    /** Radix for hexadecimal numeric entities. */
    private static final int HEX_RADIX = 16;

    /** Radix for decimal numeric entities. */
    private static final int DECIMAL_RADIX = 10;

    /** HTML tags that introduce a paragraph or hard line break. */
    private static final Set<String> BREAK_TAGS
        = Set.of("p", "br", "div", "li", "tr", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote");

    /** Decoded values for the standard named entities. */
    private static final Map<String, String> NAMED_ENTITIES
        = Map.of("amp", "&", "lt", "<", "gt", ">", "quot", "\"", "apos", "'", "nbsp", " ");

    private JavadocText() {

        // Not instantiable
    }

    /**
     * Returns the plain-text form of {@code source}.
     *
     * @param  source the Javadoc fragment; may be empty
     * @return        the plain text, with inline tags resolved, HTML
     *                tags stripped, entities decoded, and runs of
     *                horizontal whitespace collapsed
     */
    public static String toPlainText(final String source) {

        if (source.isEmpty()) {

            return source;
        }
        final String afterInlineTags = resolveInlineTags(source);
        final String afterHtml = stripHtml(afterInlineTags);
        final String afterEntities = decodeEntities(afterHtml);
        return collapseWhitespace(afterEntities);
    }

    private static String resolveInlineTags(final String source) {

        final Matcher matcher = INLINE_TAG_PATTERN.matcher(source);
        final StringBuilder out = new StringBuilder(source.length());

        while (matcher.find()) {

            final String tag = matcher.group(1);
            final String body = matcher.group(2).strip();
            matcher.appendReplacement(out, Matcher.quoteReplacement(renderInlineTag(tag, body)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String renderInlineTag(final String tag, final String body) {

        return switch (tag) {

            case "link", "linkplain", "value" -> renderReference(body);
            case "code", "literal", "index", "summary", "systemProperty" -> body;
            default -> body;
        };
    }

    private static String renderReference(final String body) {

        if (body.isEmpty()) {

            return body;
        }
        final int firstSpace = body.indexOf(' ');
        final String reference;
        final String label;

        if (firstSpace < 0) {

            reference = body;
            label = "";
        } else {

            reference = body.substring(0, firstSpace);
            label = body.substring(firstSpace + 1).strip();
        }

        if (!label.isEmpty()) {

            return label;
        }
        return normalizeReference(reference);
    }

    private static String normalizeReference(final String reference) {

        if (reference.startsWith("#")) {

            return reference.substring(1);
        }
        return reference.replace('#', '.');
    }

    private static String stripHtml(final String source) {

        final Matcher matcher = HTML_TAG_PATTERN.matcher(source);
        final StringBuilder out = new StringBuilder(source.length());

        while (matcher.find()) {

            final String tagName = matcher.group(2).toLowerCase(Locale.ROOT);
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacementFor(tagName)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String replacementFor(final String tagName) {

        if (BREAK_TAGS.contains(tagName)) {

            return "\n";
        }
        return "";
    }

    private static String decodeEntities(final String source) {

        final Matcher matcher = ENTITY_PATTERN.matcher(source);
        final StringBuilder out = new StringBuilder(source.length());

        while (matcher.find()) {

            final String body = matcher.group(1);
            final String decoded = decodeEntity(body);

            if (decoded == null) {

                matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group()));
            } else {

                matcher.appendReplacement(out, Matcher.quoteReplacement(decoded));
            }
        }
        matcher.appendTail(out);
        return out.toString();
    }

    @Nullable
    private static String decodeEntity(final String body) {

        if (body.startsWith("#x") || body.startsWith("#X")) {

            return decodeNumeric(body.substring(2), HEX_RADIX);
        }

        if (body.startsWith("#")) {

            return decodeNumeric(body.substring(1), DECIMAL_RADIX);
        }
        return NAMED_ENTITIES.get(body);
    }

    @Nullable
    private static String decodeNumeric(final String digits, final int radix) {

        if (digits.isEmpty()) {

            return null;
        }

        try {

            return toStringIfValid(Integer.parseInt(digits, radix));
        } catch (final NumberFormatException ignored) {

            return null;
        }
    }

    @Nullable
    private static String toStringIfValid(final int codePoint) {

        if (!Character.isValidCodePoint(codePoint)) {

            return null;
        }
        return new String(Character.toChars(codePoint));
    }

    private static String collapseWhitespace(final String source) {

        final String collapsed = HORIZONTAL_WHITESPACE.matcher(source).replaceAll(" ");
        final String[] lines = collapsed.split("\n", -1);
        final StringBuilder out = new StringBuilder(collapsed.length());

        for (final String rawLine: lines) {

            final String trimmed = rawLine.strip();

            if (trimmed.isEmpty()) {

                continue;
            }

            if (out.length() > 0) {

                out.append('\n');
            }
            out.append(trimmed);
        }
        return out.toString();
    }
}
