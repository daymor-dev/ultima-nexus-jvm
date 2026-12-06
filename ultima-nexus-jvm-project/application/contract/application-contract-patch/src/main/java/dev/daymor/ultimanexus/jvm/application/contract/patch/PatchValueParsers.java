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

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.format.DateTimeParseException;
import java.util.UUID;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

/**
 * Package-private parser primitives shared by
 * {@link PatchValueCoercion}'s {@code to*} methods. Holds the
 * {@code String → typed-Java} parsing helpers and the
 * narrowing-conversion guards so {@link PatchValueCoercion} stays
 * within Checkstyle's per-class method-count budget.
 *
 * <p>
 * Every helper turns a {@link CharSequence} or {@link Number} into
 * the requested target type, raising
 * {@link InvalidPatchOperationException} on failure (preserving
 * the original {@code raw} value for the diagnostic message). The
 * class is not part of the public surface — application code
 * always goes through {@link PatchValueCoercion}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PatchValueCoercion
 * @since  0.9.0
 */
final class PatchValueParsers {

    /** Lower-case literal matched by {@link #parseBoolean}. */
    private static final String TRUE_LITERAL = "true";

    /** Lower-case literal matched by {@link #parseBoolean}. */
    private static final String FALSE_LITERAL = "false";

    private PatchValueParsers() {

        // Not instantiable
    }

    static UUID parseUuid(final CharSequence text, final Object raw, final String typeName) {

        try {

            return UUID.fromString(text.toString());
        } catch (final IllegalArgumentException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static <T> T parseTemporal(
        final CharSequence text, final Object raw, final String typeName, final TemporalParser<T> parser) {

        try {

            return parser.parse(text);
        } catch (final DateTimeParseException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static BigDecimal parseBigDecimal(final CharSequence text, final Object raw, final String typeName) {

        try {

            return new BigDecimal(text.toString());
        } catch (final NumberFormatException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static BigInteger parseBigInteger(final CharSequence text, final Object raw, final String typeName) {

        try {

            return new BigInteger(text.toString());
        } catch (final NumberFormatException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static Long parseLong(final CharSequence text, final Object raw, final String typeName) {

        try {

            return Long.valueOf(text.toString());
        } catch (final NumberFormatException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static Integer parseInt(final CharSequence text, final Object raw, final String typeName) {

        try {

            return Integer.valueOf(text.toString());
        } catch (final NumberFormatException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static Short parseShort(final CharSequence text, final Object raw, final String typeName) {

        try {

            return Short.valueOf(text.toString());
        } catch (final NumberFormatException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static Byte parseByte(final CharSequence text, final Object raw, final String typeName) {

        try {

            return Byte.valueOf(text.toString());
        } catch (final NumberFormatException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static Double parseDouble(final CharSequence text, final Object raw, final String typeName) {

        try {

            return Double.valueOf(text.toString());
        } catch (final NumberFormatException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static Float parseFloat(final CharSequence text, final Object raw, final String typeName) {

        try {

            return Float.valueOf(text.toString());
        } catch (final NumberFormatException ex) {

            throw fail(raw, typeName, ex);
        }
    }

    static Boolean parseBoolean(final CharSequence text, final Object raw, final String typeName) {

        final String normalised = text.toString();

        if (TRUE_LITERAL.equalsIgnoreCase(normalised)) {

            return Boolean.TRUE;
        }

        if (FALSE_LITERAL.equalsIgnoreCase(normalised)) {

            return Boolean.FALSE;
        }
        throw fail(raw, typeName, null);
    }

    static Integer narrowToInt(final Number number, final Object raw, final String typeName) {

        final long asLong = number.longValue();

        if (asLong < Integer.MIN_VALUE || asLong > Integer.MAX_VALUE) {

            throw fail(raw, typeName, null);
        }
        return (int) asLong;
    }

    static Short narrowToShort(final Number number, final Object raw, final String typeName) {

        final long asLong = number.longValue();

        if (asLong < Short.MIN_VALUE || asLong > Short.MAX_VALUE) {

            throw fail(raw, typeName, null);
        }
        return (short) asLong;
    }

    static Byte narrowToByte(final Number number, final Object raw, final String typeName) {

        final long asLong = number.longValue();

        if (asLong < Byte.MIN_VALUE || asLong > Byte.MAX_VALUE) {

            throw fail(raw, typeName, null);
        }
        return (byte) asLong;
    }

    static InvalidPatchOperationException fail(final Object raw, final String targetTypeName, final Throwable cause) {

        final String message = "Cannot coerce JSON Patch value '" + raw + "' to " + targetTypeName;

        if (cause == null) {

            return new InvalidPatchOperationException(message);
        }
        return new InvalidPatchOperationException(message, cause);
    }

    /**
     * Function-shape used by {@link #parseTemporal} to invoke the
     * appropriate {@code java.time.*::parse} method for the target
     * type without forcing each generic invocation to write a full
     * lambda body. Captured as a named interface (instead of using
     * {@link java.util.function.Function}) so the parameter type
     * is fixed to {@link CharSequence} — every {@code java.time}
     * parser accepts that exact shape.
     *
     * @param <T> the temporal type produced by the parser.
     */
    @FunctionalInterface
    interface TemporalParser<T> {

        /**
         * Parses the given text into a temporal value.
         *
         * @param  text the text to parse.
         * @return      the parsed temporal.
         */
        T parse(CharSequence text);
    }
}
