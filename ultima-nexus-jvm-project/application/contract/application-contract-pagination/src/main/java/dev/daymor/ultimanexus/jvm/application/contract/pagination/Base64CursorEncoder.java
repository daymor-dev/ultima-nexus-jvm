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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * Default {@link CursorEncoder} producing URL-safe base64 tokens
 * over a typed, hand-rolled wire format.
 *
 * <p>
 * Each keyset entry is serialised as
 * {@code <typeMarker>:<urlEncodedValue>:<urlEncodedKey>} and
 * entries are joined by an ASCII unit-separator before being
 * base64-URL-encoded. The hand-rolled format is intentional: it
 * avoids dragging a full JSON serialiser into the cursor wire and
 * keeps the encoded tokens compact, auditable, and free of
 * default-typing security pitfalls.
 * </p>
 *
 * <p>
 * Supported value types: {@link String}, {@link UUID},
 * {@link Long}, {@link Integer}, {@link Boolean}, {@link Instant},
 * {@link LocalDate}, {@link LocalDateTime}, {@link OffsetDateTime},
 * {@link ZonedDateTime}, and any {@link Enum} (encoded by
 * {@link Enum#name()} together with its declaring class). Cursor
 * payloads are not signed; consumers requiring tamper-resistance
 * should register a competing {@link CursorEncoder} bean (e.g.
 * with HMAC) which automatically supersedes this default via
 * {@code @ConditionalOnMissingBean}.
 * </p>
 *
 * {@snippet :
 *
 * CursorEncoder encoder = new Base64CursorEncoder();
 *
 * String token = encoder.encode(cursor);
 *
 * PageRequest.Cursor restored = encoder.decode(token);
 * }
 *
 * @author Malcolm Rozé
 * @see    CursorEncoder
 * @since  0.9.0
 */
public final class Base64CursorEncoder implements CursorEncoder {

    /** Type marker for {@link String} values. */
    private static final char TYPE_STRING = 's';

    /** Type marker for {@link UUID} values. */
    private static final char TYPE_UUID = 'u';

    /** Type marker for {@link Long} values. */
    private static final char TYPE_LONG = 'l';

    /** Type marker for {@link Integer} values. */
    private static final char TYPE_INT = 'i';

    /** Type marker for {@link Boolean} values. */
    private static final char TYPE_BOOLEAN = 'b';

    /** Type marker for {@link Instant} values. */
    private static final char TYPE_INSTANT = 't';

    /** Type marker for {@link LocalDate} values. */
    private static final char TYPE_LOCAL_DATE = 'd';

    /** Type marker for {@link LocalDateTime} values. */
    private static final char TYPE_LOCAL_DATE_TIME = 'D';

    /** Type marker for {@link OffsetDateTime} values. */
    private static final char TYPE_OFFSET_DATE_TIME = 'O';

    /** Type marker for {@link ZonedDateTime} values. */
    private static final char TYPE_ZONED_DATE_TIME = 'Z';

    /**
     * Type marker for {@link Enum} values. The encoded value
     * carries both the declaring class FQN and the enum constant
     * name separated by {@link #ENUM_SEPARATOR}.
     */
    private static final char TYPE_ENUM = 'e';

    /** Separator between an enum's declaring class FQN and constant name. */
    private static final char ENUM_SEPARATOR = '|';

    /**
     * ASCII unit separator (US, 0x1F) joining encoded entries
     * within a single cursor token.
     */
    private static final char ENTRY_DELIM = 0x1F;

    /**
     * ASCII record separator (RS, 0x1E) splitting the type
     * marker, value, and key parts of a single entry.
     */
    private static final char FIELD_DELIM = 0x1E;

    /** Number of fields (type marker, value, key) per encoded entry. */
    private static final int FIELDS_PER_ENTRY = 3;

    /** Index of the type marker within an encoded entry's split. */
    private static final int FIELD_INDEX_TYPE = 0;

    /** Index of the encoded value within an encoded entry's split. */
    private static final int FIELD_INDEX_VALUE = 1;

    /** Index of the property key within an encoded entry's split. */
    private static final int FIELD_INDEX_KEY = 2;

    /** Lookup from type marker to value-decoder. */
    private static final Map<Character, Function<String, Object>> DECODERS = Map.ofEntries(
        Map.entry(TYPE_STRING, raw -> raw), Map.entry(TYPE_UUID, UUID::fromString), Map.entry(TYPE_LONG, Long::valueOf),
        Map.entry(TYPE_INT, Integer::valueOf), Map.entry(TYPE_BOOLEAN, Boolean::valueOf),
        Map.entry(TYPE_INSTANT, Instant::parse), Map.entry(TYPE_LOCAL_DATE, LocalDate::parse),
        Map.entry(TYPE_LOCAL_DATE_TIME, LocalDateTime::parse), Map.entry(TYPE_OFFSET_DATE_TIME, OffsetDateTime::parse),
        Map.entry(TYPE_ZONED_DATE_TIME, ZonedDateTime::parse), Map.entry(TYPE_ENUM, Base64CursorEncoder::decodeEnum));

    @Override
    public String encode(final PageRequest.Cursor cursor) {

        Objects.requireNonNull(cursor, "cursor");
        final StringBuilder buffer = new StringBuilder();
        boolean first = true;

        for (final Map.Entry<String, Object> entry: cursor.keyset().entrySet()) {

            if (!first) {

                buffer.append(ENTRY_DELIM);
            }
            appendEncodedEntry(buffer, entry.getKey(), entry.getValue());
            first = false;
        }
        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(buffer.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public PageRequest.Cursor decode(final String token) {

        Objects.requireNonNull(token, "token");

        if (token.isBlank()) {

            throw new IllegalArgumentException("token must not be blank");
        }
        final byte[] decoded = decodeBase64(token);
        final String payload = new String(decoded, StandardCharsets.UTF_8);
        final Map<String, Object> keyset = new LinkedHashMap<>();

        for (final String entry: payload.split(String.valueOf(ENTRY_DELIM))) {

            decodeEntryInto(keyset, entry);
        }
        return PageRequest.Cursor.forKeyset(keyset);
    }

    private static void appendEncodedEntry(final StringBuilder buffer, final String key, final Object value) {

        buffer.append(typeMarkerOf(value))
            .append(FIELD_DELIM)
            .append(encodeValue(value))
            .append(FIELD_DELIM)
            .append(key);
    }

    private static char typeMarkerOf(final Object value) {

        if (value == null) {

            throw new IllegalArgumentException("cursor values must not be null");
        }
        return switch (value) {

            case String ignored -> TYPE_STRING;
            case UUID ignored -> TYPE_UUID;
            case Long ignored -> TYPE_LONG;
            case Integer ignored -> TYPE_INT;
            case Boolean ignored -> TYPE_BOOLEAN;
            case Instant ignored -> TYPE_INSTANT;
            case LocalDate ignored -> TYPE_LOCAL_DATE;
            case LocalDateTime ignored -> TYPE_LOCAL_DATE_TIME;
            case OffsetDateTime ignored -> TYPE_OFFSET_DATE_TIME;
            case ZonedDateTime ignored -> TYPE_ZONED_DATE_TIME;
            case Enum<?> ignored -> TYPE_ENUM;
            default
                -> throw new IllegalArgumentException("unsupported cursor value type: " + value.getClass().getName());
        };
    }

    private static String encodeValue(final Object value) {

        if (value instanceof final Enum<?> enumValue) {

            return enumValue.getDeclaringClass().getName() + ENUM_SEPARATOR + enumValue.name();
        }
        return value.toString();
    }

    private static byte[] decodeBase64(final String token) {

        try {

            return Base64.getUrlDecoder().decode(token);
        } catch (final IllegalArgumentException ex) {

            throw new IllegalArgumentException("invalid base64 cursor token", ex);
        }
    }

    private static void decodeEntryInto(final Map<String, Object> keyset, final String entry) {

        final String[] fields = entry.split(String.valueOf(FIELD_DELIM), -1);

        if (fields.length != FIELDS_PER_ENTRY || fields[FIELD_INDEX_TYPE].length() != 1) {

            throw new IllegalArgumentException("malformed cursor entry: " + entry);
        }
        final String key = fields[FIELD_INDEX_KEY];

        if (key.isEmpty()) {

            throw new IllegalArgumentException("cursor entry missing property key: " + entry);
        }
        final char typeMarker = fields[FIELD_INDEX_TYPE].charAt(0);
        keyset.put(key, decodeValue(typeMarker, fields[FIELD_INDEX_VALUE]));
    }

    private static Object decodeValue(final char typeMarker, final String raw) {

        final Function<String, Object> decoder = DECODERS.get(typeMarker);

        if (decoder == null) {

            throw new IllegalArgumentException("unknown cursor type marker '" + typeMarker + '\'');
        }

        try {

            return decoder.apply(raw);
        } catch (final IllegalArgumentException | DateTimeParseException ex) {

            throw new IllegalArgumentException("invalid cursor value '" + raw + "' for type " + typeMarker, ex);
        }
    }

    private static Object decodeEnum(final String raw) {

        final int separator = raw.indexOf(ENUM_SEPARATOR);

        if (separator <= 0 || separator == raw.length() - 1) {

            throw new IllegalArgumentException("malformed enum cursor value: " + raw);
        }
        final String fqn = raw.substring(0, separator);
        final String constantName = raw.substring(separator + 1);

        try {

            @SuppressWarnings({
                "unchecked", "rawtypes"
            })
            final Class<? extends Enum> enumClass = (Class<? extends Enum>) Class.forName(fqn);
            @SuppressWarnings("unchecked")
            final Enum<?> result = Enum.valueOf(enumClass, constantName);
            return result;
        } catch (final ClassNotFoundException ex) {

            throw new IllegalArgumentException("enum class not found: " + fqn, ex);
        }
    }
}
