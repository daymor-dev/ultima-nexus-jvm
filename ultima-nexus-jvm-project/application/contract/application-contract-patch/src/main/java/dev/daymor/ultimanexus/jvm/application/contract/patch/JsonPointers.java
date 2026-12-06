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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

/**
 * Pure-Java RFC 6901 JSON Pointer utilities used by the per-entity
 * {@link PatchApplier} implementations the framework generates for
 * RFC 6902 {@link JsonPatch} application.
 *
 * <p>
 * RFC 6901 defines a JSON Pointer as a sequence of {@code /}-prefixed
 * reference tokens with the escape sequences {@code ~0} → {@code ~}
 * and {@code ~1} → {@code /}. The empty string is the root pointer.
 * This class provides a tiny, dependency-free decoder that returns
 * the unescaped reference tokens as a plain {@code String[]} — the
 * generated applier walks the array one position at a time, drilling
 * into nested embeddables and collections without any reflection or
 * runtime JSON-tree library.
 * </p>
 *
 * <p>
 * Keeping this utility in {@code application-contract-patch} (a
 * plain-Java module) means the contract layer stays free of Jackson
 * / DSL-JSON / any other vendor library while the generated code
 * still has typed access to the pointer-walking primitive.
 * </p>
 *
 * {@snippet :
 *
 * String[] segments = JsonPointers.segments("/address/city"); // ["address", "city"]
 *
 * String[] root = JsonPointers.segments(""); // []
 *
 * int index = JsonPointers.parseArrayIndexExisting("3", 5); // 3
 *
 * int append = JsonPointers.parseArrayIndexAllowAppend("-", 5); // 5
 * }
 *
 * @author Malcolm Rozé
 * @see    JsonPatch
 * @see    JsonPatchOperation
 * @since  0.9.0
 */
public final class JsonPointers {

    /** RFC 6901 token used to denote append at the end of an array. */
    public static final String ARRAY_APPEND_TOKEN = "-";

    /** Empty-segment array returned for the root pointer. */
    private static final String[] EMPTY_SEGMENTS = new String[0];

    /** Argument name used by the {@link Objects#requireNonNull} guards on segment-typed parameters. */
    private static final String SEGMENT_ARG_NAME = "segment";

    /** Prefix of the bounds-violation message thrown by both array-index parsers. */
    private static final String ARRAY_BOUNDS_PREFIX = "Array index out of bounds: '";

    /** Suffix of the bounds-violation message thrown by both array-index parsers. */
    private static final String ARRAY_BOUNDS_SUFFIX = "' for list of size ";

    /** RFC 6901 reference-token separator. */
    private static final char SEPARATOR = '/';

    /** RFC 6901 escape-sequence introducer character. */
    private static final char ESCAPE_CHAR = '~';

    /** ASCII digit '0' — also flags the reject-leading-zeros check. */
    private static final char DIGIT_ZERO = '0';

    /** ASCII digit '9'. */
    private static final char DIGIT_NINE = '9';

    private JsonPointers() {

        // Not instantiable
    }

    /**
     * Decodes the given RFC 6901 JSON Pointer into its reference
     * tokens, applying the {@code ~1} → {@code /} and {@code ~0} →
     * {@code ~} unescape rules in the order mandated by the RFC
     * (reverse of the escape order).
     *
     * <p>
     * The empty string maps to a zero-length array (the root
     * pointer). All other valid pointers must start with {@code /};
     * any other input raises
     * {@link InvalidPatchOperationException} so the framework's
     * exception adapter surfaces a clean HTTP 400 response.
     * </p>
     *
     * {@snippet :
     *
     * String[] simple = JsonPointers.segments("/name"); // ["name"]
     *
     * String[] nested = JsonPointers.segments("/address/city"); // ["address", "city"]
     *
     * String[] escaped = JsonPointers.segments("/a~1b/c~0d"); // ["a/b", "c~d"]
     * }
     *
     * @param  pointer                        the JSON Pointer, possibly
     *                                        empty.
     * @return                                the unescaped reference tokens
     *                                        in document order.
     * @throws InvalidPatchOperationException if the pointer is non-empty
     *                                        and does not start with
     *                                        {@code /}.
     * @throws NullPointerException           if {@code pointer} is
     *                                        {@code null}.
     */
    public static String[] segments(final String pointer) {

        Objects.requireNonNull(pointer, "pointer");

        if (pointer.isEmpty()) {

            return EMPTY_SEGMENTS;
        }

        if (pointer.charAt(0) != SEPARATOR) {

            throw new InvalidPatchOperationException(
                "RFC 6901 JSON Pointer must start with '/' or be empty: '" + pointer + "'");
        }

        final List<String> tokens = new ArrayList<>();
        final int len = pointer.length();
        int start = 1;

        for (int i = 1; i <= len; i++) {

            if (i == len || pointer.charAt(i) == SEPARATOR) {

                tokens.add(unescape(pointer.substring(start, i)));
                start = i + 1;
            }
        }
        return tokens.toArray(EMPTY_SEGMENTS);
    }

    /**
     * Parses an RFC 6901 array reference token referencing an
     * existing list element. Numeric tokens are parsed as decimal
     * integers and validated against {@code [0, listSize)};
     * {@value #ARRAY_APPEND_TOKEN} is rejected because there is
     * nothing to append in a read / remove / replace context.
     *
     * <p>
     * Use this overload for the RFC 6902 {@code remove},
     * {@code replace}, {@code test}, {@code copy} (source side),
     * and {@code move} (source side) verbs.
     * </p>
     *
     * {@snippet :
     *
     * int existing = JsonPointers.parseArrayIndexExisting("2", 5); // 2
     * }
     *
     * @param  segment                        the reference token to parse.
     * @param  listSize                       the current size of the
     *                                        target list.
     * @return                                the resolved zero-based index.
     * @throws InvalidPatchOperationException if the token is not a valid
     *                                        decimal index in
     *                                        {@code [0, listSize)}.
     */
    public static int parseArrayIndexExisting(final String segment, final int listSize) {

        Objects.requireNonNull(segment, SEGMENT_ARG_NAME);
        final int index = parseDecimal(segment);

        if (index < 0 || index > listSize - 1) {

            throw new InvalidPatchOperationException(ARRAY_BOUNDS_PREFIX + segment + ARRAY_BOUNDS_SUFFIX + listSize);
        }
        return index;
    }

    /**
     * Parses an RFC 6901 array reference token in append mode. The
     * literal {@value #ARRAY_APPEND_TOKEN} resolves to
     * {@code listSize}; numeric tokens are validated against
     * {@code [0, listSize]}.
     *
     * <p>
     * Use this overload for the RFC 6902 {@code add} verb and the
     * destination side of {@code copy} / {@code move}.
     * </p>
     *
     * {@snippet :
     *
     * int append = JsonPointers.parseArrayIndexAllowAppend("-", 5); // 5
     *
     * int insert = JsonPointers.parseArrayIndexAllowAppend("3", 5); // 3
     * }
     *
     * @param  segment                        the reference token to parse.
     * @param  listSize                       the current size of the
     *                                        target list.
     * @return                                the resolved zero-based index
     *                                        in {@code [0, listSize]}.
     * @throws InvalidPatchOperationException if the token is not a valid
     *                                        decimal index in
     *                                        {@code [0, listSize]} (or the
     *                                        append literal).
     */
    public static int parseArrayIndexAllowAppend(final String segment, final int listSize) {

        Objects.requireNonNull(segment, SEGMENT_ARG_NAME);

        if (ARRAY_APPEND_TOKEN.equals(segment)) {

            return listSize;
        }
        final int index = parseDecimal(segment);

        if (index < 0 || index > listSize) {

            throw new InvalidPatchOperationException(ARRAY_BOUNDS_PREFIX + segment + ARRAY_BOUNDS_SUFFIX + listSize);
        }
        return index;
    }

    /**
     * Escapes a single RFC 6901 reference token so it can be safely
     * concatenated into a JSON Pointer string. Replaces {@code ~}
     * with {@code ~0} first, then {@code /} with {@code ~1} — the
     * order mandated by the RFC.
     *
     * @param  token the raw token.
     * @return       the escaped token suitable for inclusion after a
     *               leading {@code /}.
     */
    public static String escape(final String token) {

        Objects.requireNonNull(token, "token");
        return token.replace("~", "~0").replace("/", "~1");
    }

    private static String unescape(final String token) {

        if (token.indexOf(ESCAPE_CHAR) < 0) {

            return token;
        }
        return token.replace("~1", "/").replace("~0", "~");
    }

    private static int parseDecimal(final String segment) {

        rejectEmpty(segment);
        rejectLeadingZero(segment);
        rejectNonDigits(segment);

        try {

            return Integer.parseInt(segment);
        } catch (final NumberFormatException ex) {

            throw new InvalidPatchOperationException("Array index reference token overflows int: '" + segment + "'",
                ex);
        }
    }

    private static void rejectEmpty(final String segment) {

        if (segment.isEmpty()) {

            throw new InvalidPatchOperationException("Array index reference token must not be empty");
        }
    }

    private static void rejectLeadingZero(final String segment) {

        if (segment.length() > 1 && segment.charAt(0) == DIGIT_ZERO) {

            throw new InvalidPatchOperationException(
                "Array index reference token must not have leading zeros: '" + segment + "'");
        }
    }

    private static void rejectNonDigits(final String segment) {

        for (int i = 0; i < segment.length(); i++) {

            final char ch = segment.charAt(i);

            if (ch < DIGIT_ZERO || ch > DIGIT_NINE) {

                throw new InvalidPatchOperationException(
                    "Array index reference token must be a non-negative decimal: '" + segment + "'");
            }
        }
    }
}
