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
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

/**
 * Plain-Java coercion helper that bridges loosely-typed JSON-tree
 * values produced by an HTTP-edge deserializer (Jackson, DSL-JSON,
 * Gson, …) into the strongly-typed Java values expected by the
 * generated {@link PatchApplier} implementations.
 *
 * <p>
 * RFC 6902 / RFC 7396 patch payloads carry their values as untyped
 * JSON nodes — strings, numbers, booleans, {@code null}, arrays,
 * objects. By the time they reach the generated applier they have
 * been turned into Java primitives or wrapper classes by whichever
 * deserializer the application is configured with — and different
 * deserializers make different choices for the same JSON token:
 * </p>
 * <ul>
 * <li>A JSON number such as {@code 42} arrives as {@link Integer}
 * under Jackson (default {@code DeserializationFeature}) but as
 * {@link Long} under DSL-JSON.</li>
 * <li>A JSON string such as
 * {@code "123e4567-e89b-12d3-a456-426614174000"} always arrives
 * as {@link String} — there is no JSON token for {@link UUID},
 * {@link Instant}, {@link LocalDate}, {@link LocalDateTime},
 * {@link OffsetDateTime}, or {@link Enum}.</li>
 * <li>A JSON number such as {@code 9.99} arrives as
 * {@link Double} under both deserializers, but the target
 * field may be {@link BigDecimal} (currency, scientific) where
 * a direct cast would be unsafe.</li>
 * </ul>
 *
 * <p>
 * The generated walker dispatches on the target field's declared
 * type and calls the appropriate {@code to*} method below. The
 * helpers accept any {@link Number} subtype for numeric coercions
 * and {@link CharSequence} for string-shaped types so that both
 * Jackson and DSL-JSON outputs (and any other JSR-374 / JSR-353
 * tree style) work without a vendor-specific shim. A {@code null}
 * input is preserved as a {@code null} output — RFC 6902
 * {@code add} / {@code replace} explicitly allow JSON null as a
 * value.
 * </p>
 *
 * <p>
 * All methods throw {@link InvalidPatchOperationException} when the
 * supplied value is neither {@code null} nor convertible to the
 * target type — the same exception the rest of the patch pipeline
 * surfaces as a 400-level diagnostic to the client.
 * </p>
 *
 * {@snippet :
 *
 * UUID id = PatchValueCoercion.toUuid(rawValue); // "123e4567-…" -> UUID
 *
 * Instant ts = PatchValueCoercion.toInstant(rawValue); // "2026-05-06T12:34:56Z" -> Instant
 *
 * BigDecimal price = PatchValueCoercion.toBigDecimal(rawValue); // 9.99 (Double) -> BigDecimal
 *
 * Status status = PatchValueCoercion.toEnum(Status.class, rawValue); // "ACTIVE" -> Status.ACTIVE
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchApplier
 * @see    InvalidPatchOperationException
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class PatchValueCoercion {

    /** Target-type label used in {@link #toUuid} error messages. */
    private static final String UUID_TYPE = "java.util.UUID";

    /** Target-type label used in {@link #toInstant} error messages. */
    private static final String INSTANT_TYPE = "java.time.Instant";

    /** Target-type label used in {@link #toLocalDate} error messages. */
    private static final String LOCAL_DATE_TYPE = "java.time.LocalDate";

    /** Target-type label used in {@link #toLocalDateTime} error messages. */
    private static final String LOCAL_DATE_TIME_TYPE = "java.time.LocalDateTime";

    /** Target-type label used in {@link #toOffsetDateTime} error messages. */
    private static final String OFFSET_DATE_TIME_TYPE = "java.time.OffsetDateTime";

    /** Target-type label used in {@link #toBigDecimal} error messages. */
    private static final String BIG_DECIMAL_TYPE = "java.math.BigDecimal";

    /** Target-type label used in {@link #toBigInteger} error messages. */
    private static final String BIG_INTEGER_TYPE = "java.math.BigInteger";

    /** Target-type label used in {@link #toLongValue} error messages. */
    private static final String LONG_TYPE = "java.lang.Long";

    /** Target-type label used in {@link #toIntValue} error messages. */
    private static final String INTEGER_TYPE = "java.lang.Integer";

    /** Target-type label used in {@link #toShortValue} error messages. */
    private static final String SHORT_TYPE = "java.lang.Short";

    /** Target-type label used in {@link #toByteValue} error messages. */
    private static final String BYTE_TYPE = "java.lang.Byte";

    /** Target-type label used in {@link #toDoubleValue} error messages. */
    private static final String DOUBLE_TYPE = "java.lang.Double";

    /** Target-type label used in {@link #toFloatValue} error messages. */
    private static final String FLOAT_TYPE = "java.lang.Float";

    /** Target-type label used in {@link #toBooleanValue} error messages. */
    private static final String BOOLEAN_TYPE = "java.lang.Boolean";

    private PatchValueCoercion() {

        // Not instantiable
    }

    /**
     * Coerces a raw JSON-tree value into a {@link UUID}. Accepts
     * {@code null} (returns {@code null}), an existing {@link UUID}
     * instance, or any {@link CharSequence} parseable by
     * {@link UUID#fromString(String)}.
     *
     * @param  raw                            the raw value from the
     *                                        patch payload.
     * @return                                the coerced {@link UUID},
     *                                        or {@code null} if
     *                                        {@code raw} is
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static UUID toUuid(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final UUID uuid -> uuid;
            case final CharSequence text -> PatchValueParsers.parseUuid(text, raw, UUID_TYPE);
            default -> throw PatchValueParsers.fail(raw, UUID_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into an {@link Instant}. Accepts
     * {@code null}, an existing {@link Instant} instance, or any
     * {@link CharSequence} parseable by {@link Instant#parse}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link Instant}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static Instant toInstant(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final Instant instant -> instant;
            case final CharSequence text -> PatchValueParsers.parseTemporal(text, raw, INSTANT_TYPE, Instant::parse);
            default -> throw PatchValueParsers.fail(raw, INSTANT_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a {@link LocalDate}.
     * Accepts {@code null}, an existing {@link LocalDate}, or an
     * ISO-8601 {@link CharSequence}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link LocalDate}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static LocalDate toLocalDate(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final LocalDate date -> date;
            case final CharSequence text
                -> PatchValueParsers.parseTemporal(text, raw, LOCAL_DATE_TYPE, LocalDate::parse);
            default -> throw PatchValueParsers.fail(raw, LOCAL_DATE_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a {@link LocalDateTime}.
     * Accepts {@code null}, an existing {@link LocalDateTime}, or
     * an ISO-8601 {@link CharSequence}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link LocalDateTime},
     *                                        or {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static LocalDateTime toLocalDateTime(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final LocalDateTime dateTime -> dateTime;
            case final CharSequence text
                -> PatchValueParsers.parseTemporal(text, raw, LOCAL_DATE_TIME_TYPE, LocalDateTime::parse);
            default -> throw PatchValueParsers.fail(raw, LOCAL_DATE_TIME_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into an {@link OffsetDateTime}.
     * Accepts {@code null}, an existing {@link OffsetDateTime}, or
     * an ISO-8601 {@link CharSequence}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link OffsetDateTime},
     *                                        or {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static OffsetDateTime toOffsetDateTime(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final OffsetDateTime offsetDateTime -> offsetDateTime;
            case final CharSequence text
                -> PatchValueParsers.parseTemporal(text, raw, OFFSET_DATE_TIME_TYPE, OffsetDateTime::parse);
            default -> throw PatchValueParsers.fail(raw, OFFSET_DATE_TIME_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into an {@link Enum} constant
     * of the given type. Accepts {@code null}, an instance of the
     * exact enum class, or any {@link CharSequence} naming a
     * declared constant of {@code enumType}.
     *
     * @param  enumType                       the target enum class.
     * @param  raw                            the raw value.
     * @param  <E>                            the enum type.
     * @return                                the resolved enum
     *                                        constant, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static <E extends Enum<E>> E toEnum(final Class<E> enumType, final @Nullable Object raw) {

        if (raw == null) {

            return null;
        }

        if (enumType.isInstance(raw)) {

            return enumType.cast(raw);
        }

        if (raw instanceof final CharSequence text) {

            try {

                return Enum.valueOf(enumType, text.toString());
            } catch (final IllegalArgumentException ex) {

                throw PatchValueParsers.fail(raw, enumType.getName(), ex);
            }
        }
        throw PatchValueParsers.fail(raw, enumType.getName(), null);
    }

    /**
     * Coerces a raw JSON-tree value into a {@link BigDecimal}.
     * Accepts {@code null}, an existing {@link BigDecimal}, any
     * other {@link Number} (including {@link Double}, {@link Long},
     * {@link Integer}, {@link BigInteger}), or any
     * {@link CharSequence} parseable by
     * {@link BigDecimal#BigDecimal(String)}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link BigDecimal}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static BigDecimal toBigDecimal(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final BigDecimal value -> value;
            case final BigInteger value -> new BigDecimal(value);
            case final Number number -> BigDecimal.valueOf(number.doubleValue());
            case final CharSequence text -> PatchValueParsers.parseBigDecimal(text, raw, BIG_DECIMAL_TYPE);
            default -> throw PatchValueParsers.fail(raw, BIG_DECIMAL_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a {@link BigInteger}.
     * Accepts {@code null}, an existing {@link BigInteger}, any
     * other integral {@link Number}, or any decimal-integer
     * {@link CharSequence}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link BigInteger}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static BigInteger toBigInteger(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final BigInteger value -> value;
            case final BigDecimal value -> value.toBigIntegerExact();
            case final Number number -> BigInteger.valueOf(number.longValue());
            case final CharSequence text -> PatchValueParsers.parseBigInteger(text, raw, BIG_INTEGER_TYPE);
            default -> throw PatchValueParsers.fail(raw, BIG_INTEGER_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a boxed {@link Long}.
     * Accepts {@code null}, any {@link Number}, or any
     * decimal-integer {@link CharSequence}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link Long}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static Long toLongValue(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final Number number -> number.longValue();
            case final CharSequence text -> PatchValueParsers.parseLong(text, raw, LONG_TYPE);
            default -> throw PatchValueParsers.fail(raw, LONG_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a boxed {@link Integer}.
     * Accepts {@code null}, any {@link Number} (rejecting values
     * that overflow {@code int}), or any decimal-integer
     * {@link CharSequence}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link Integer}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced or overflows
     *                                        {@code int}.
     */
    @Nullable
    public static Integer toIntValue(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final Number number -> PatchValueParsers.narrowToInt(number, raw, INTEGER_TYPE);
            case final CharSequence text -> PatchValueParsers.parseInt(text, raw, INTEGER_TYPE);
            default -> throw PatchValueParsers.fail(raw, INTEGER_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a boxed {@link Short}.
     * Same shape as {@link #toIntValue} but with {@code short}
     * bounds.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link Short}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced or overflows
     *                                        {@code short}.
     */
    @Nullable
    public static Short toShortValue(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final Number number -> PatchValueParsers.narrowToShort(number, raw, SHORT_TYPE);
            case final CharSequence text -> PatchValueParsers.parseShort(text, raw, SHORT_TYPE);
            default -> throw PatchValueParsers.fail(raw, SHORT_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a boxed {@link Byte}. Same
     * shape as {@link #toIntValue} but with {@code byte} bounds.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link Byte}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced or overflows
     *                                        {@code byte}.
     */
    @Nullable
    public static Byte toByteValue(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final Number number -> PatchValueParsers.narrowToByte(number, raw, BYTE_TYPE);
            case final CharSequence text -> PatchValueParsers.parseByte(text, raw, BYTE_TYPE);
            default -> throw PatchValueParsers.fail(raw, BYTE_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a boxed {@link Double}.
     * Accepts {@code null}, any {@link Number}, or any
     * {@link CharSequence} parseable by {@link Double#parseDouble}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link Double}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static Double toDoubleValue(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final Number number -> number.doubleValue();
            case final CharSequence text -> PatchValueParsers.parseDouble(text, raw, DOUBLE_TYPE);
            default -> throw PatchValueParsers.fail(raw, DOUBLE_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a boxed {@link Float}.
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link Float}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static Float toFloatValue(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final Number number -> number.floatValue();
            case final CharSequence text -> PatchValueParsers.parseFloat(text, raw, FLOAT_TYPE);
            default -> throw PatchValueParsers.fail(raw, FLOAT_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a boxed {@link Boolean}.
     * Accepts {@code null}, an existing {@link Boolean}, or a
     * {@link CharSequence} equal to {@code "true"} or
     * {@code "false"} (case-insensitive).
     *
     * @param  raw                            the raw value.
     * @return                                the coerced
     *                                        {@link Boolean}, or
     *                                        {@code null}.
     * @throws InvalidPatchOperationException if the value cannot be
     *                                        coerced.
     */
    @Nullable
    public static Boolean toBooleanValue(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final Boolean value -> value;
            case final CharSequence text -> PatchValueParsers.parseBoolean(text, raw, BOOLEAN_TYPE);
            default -> throw PatchValueParsers.fail(raw, BOOLEAN_TYPE, null);
        };
    }

    /**
     * Coerces a raw JSON-tree value into a {@link String}. Accepts
     * {@code null}, an existing {@link String}, or any
     * {@link CharSequence}; everything else is converted via
     * {@link Object#toString()}.
     *
     * @param  raw the raw value.
     * @return     the coerced {@link String}, or {@code null}.
     */
    @Nullable
    public static String toStringValue(final @Nullable Object raw) {

        return switch (raw) {

            case null -> null;
            case final String value -> value;
            case final CharSequence text -> text.toString();
            default -> raw.toString();
        };
    }
}
