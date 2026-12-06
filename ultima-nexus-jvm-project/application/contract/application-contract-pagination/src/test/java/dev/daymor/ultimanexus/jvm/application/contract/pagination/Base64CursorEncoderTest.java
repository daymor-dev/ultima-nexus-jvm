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
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Base64CursorEncoder} round-trip across
 * the supported value types and rejection of malformed input.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class Base64CursorEncoderTest {

    /** Property name for the primary cursor key in tests. */
    private static final String NAME_KEY = "name";

    /** Property name for the secondary cursor key in tests. */
    private static final String ID_KEY = "id";

    /** Property name reused across temporal-type round-trip tests. */
    private static final String DATE_KEY = "occurredAt";

    /** Property name used by the order-preservation test. */
    private static final String FIRST_KEY = "z";

    /** Second property name used by the order-preservation test. */
    private static final String SECOND_KEY = "a";

    /** Third property name used by the order-preservation test. */
    private static final String THIRD_KEY = "m";

    /** Sample numeric tiebreaker. */
    private static final long ID_VALUE = 42L;

    /** Sample integer rank used by the integer round-trip test. */
    private static final int RANK_VALUE = 7;

    /** Sample string value used in round-trip tests. */
    private static final String NAME_VALUE = "Alice";

    /** Sample string value used by round-trip and order tests. */
    private static final long FIRST_VALUE = 1L;

    /** Sample string value used by order tests. */
    private static final long SECOND_VALUE = 2L;

    /** Sample string value used by order tests. */
    private static final long THIRD_VALUE = 3L;

    /**
     * ASCII record separator (RS, 0x1E) splitting type marker, value, and key in each cursor entry.
     * Mirrors {@code Base64CursorEncoder.FIELD_DELIM} (package-private and not exposed) so the
     * validation tests can build hand-crafted malformed payloads.
     */
    private static final char FIELD_DELIM = 0x1E;

    /** Synthetic value payload reused across hand-crafted malformed-entry tests. */
    private static final String SAMPLE_VALUE = "value";

    /** Synthetic key payload reused across hand-crafted malformed-entry tests. */
    private static final String SAMPLE_KEY = "key";

    /** Diagnostic substring asserting that the entry was rejected as malformed. */
    private static final String MALFORMED_FRAGMENT = "malformed";

    /** Trailing fragment used to push an entry to 4 fields. */
    private static final String EXTRA_FIELD = "extra";

    /** Encoder under test. */
    private Base64CursorEncoder encoder;

    @BeforeEach
    void setUp() {

        encoder = new Base64CursorEncoder();
    }

    private static PageRequest.Cursor cursorOf(final Map<String, Object> keyset) {

        return PageRequest.Cursor.forKeyset(keyset);
    }

    private PageRequest.Cursor roundTrip(final Map<String, Object> keyset) {

        final String token = encoder.encode(cursorOf(keyset));
        return encoder.decode(token);
    }

    private static String encodeToToken(final String payload) {

        return Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    }

    @Nested
    class RoundTrip {

        @Test
        void shouldRoundTripStringAndLong() {

            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(NAME_KEY, NAME_VALUE);
            keyset.put(ID_KEY, ID_VALUE);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsExactly(Map.entry(NAME_KEY, NAME_VALUE), Map.entry(ID_KEY, ID_VALUE));
        }

        @Test
        void shouldRoundTripUuid() {

            final UUID id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(ID_KEY, id);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(ID_KEY, id);
        }

        @Test
        void shouldRoundTripInteger() {

            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(NAME_KEY, RANK_VALUE);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(NAME_KEY, RANK_VALUE);
        }

        @Test
        void shouldRoundTripBoolean() {

            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(NAME_KEY, true);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(NAME_KEY, true);
        }

        @Test
        void shouldRoundTripInstant() {

            final Instant instant = Instant.parse("2026-04-25T10:00:00Z");
            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(DATE_KEY, instant);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(DATE_KEY, instant);
        }

        @Test
        void shouldRoundTripLocalDate() {

            final LocalDate date = LocalDate.of(2026, 4, 25);
            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(DATE_KEY, date);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(DATE_KEY, date);
        }

        @Test
        void shouldRoundTripLocalDateTime() {

            final LocalDateTime dateTime = LocalDateTime.of(2026, 4, 25, 10, 30, 0);
            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(DATE_KEY, dateTime);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(DATE_KEY, dateTime);
        }

        @Test
        void shouldRoundTripOffsetDateTime() {

            final OffsetDateTime offsetDateTime = OffsetDateTime.of(2026, 4, 25, 10, 30, 0, 0, ZoneOffset.ofHours(9));
            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(DATE_KEY, offsetDateTime);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(DATE_KEY, offsetDateTime);
        }

        @Test
        void shouldRoundTripZonedDateTime() {

            final ZonedDateTime zonedDateTime = ZonedDateTime.parse("2026-04-25T10:30:00+09:00[Asia/Tokyo]");
            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(DATE_KEY, zonedDateTime);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(DATE_KEY, zonedDateTime);
        }

        @Test
        void shouldRoundTripEnum() {

            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(NAME_KEY, SampleStatus.ACTIVE);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset()).containsEntry(NAME_KEY, SampleStatus.ACTIVE);
        }

        @Test
        void shouldPreserveEntryOrder() {

            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(FIRST_KEY, FIRST_VALUE);
            keyset.put(SECOND_KEY, SECOND_VALUE);
            keyset.put(THIRD_KEY, THIRD_VALUE);

            final PageRequest.Cursor restored = roundTrip(keyset);

            assertThat(restored.keyset().keySet()).containsExactly(FIRST_KEY, SECOND_KEY, THIRD_KEY);
        }
    }

    @Nested
    class TokenShape {

        @Test
        void shouldEmitUrlSafeBase64WithoutPadding() {

            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(NAME_KEY, "value+with/special=chars");
            final String token = encoder.encode(cursorOf(keyset));

            assertThat(token).doesNotContain("=").doesNotContain("+").doesNotContain("/");
            assertThat(Base64.getUrlDecoder().decode(token)).isNotEmpty();
        }
    }

    @Nested
    class Validation {

        @Test
        void shouldThrowWhenDecodingBlankToken() {

            assertThatThrownBy(() -> encoder.decode(" ")).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldThrowWhenDecodingMalformedBase64() {

            assertThatThrownBy(() -> encoder.decode("!!!not-base64!!!")).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldThrowWhenEncodingUnsupportedType() {

            final Map<String, Object> keyset = new LinkedHashMap<>();
            keyset.put(NAME_KEY, new Object());

            assertThatThrownBy(() -> encoder.encode(cursorOf(keyset))).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldThrowWhenDecodingUnknownTypeMarker() {

            final byte[] payload = "?valuekey".getBytes(StandardCharsets.UTF_8);
            final String token = Base64.getUrlEncoder().withoutPadding().encodeToString(payload);

            assertThatThrownBy(() -> encoder.decode(token)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldRejectEntryWithFewerThanThreeFields() {

            final String payload = "s" + FIELD_DELIM + SAMPLE_VALUE;
            final String token = encodeToToken(payload);

            assertThatThrownBy(() -> encoder.decode(token)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(MALFORMED_FRAGMENT);
        }

        @Test
        void shouldRejectEntryWithMoreThanThreeFields() {

            final String payload
                = "s" + FIELD_DELIM + SAMPLE_VALUE + FIELD_DELIM + SAMPLE_KEY + FIELD_DELIM + EXTRA_FIELD;
            final String token = encodeToToken(payload);

            assertThatThrownBy(() -> encoder.decode(token)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(MALFORMED_FRAGMENT);
        }

        @Test
        void shouldRejectEntryWithEmptyTypeMarker() {

            final String payload = new StringBuilder().append(FIELD_DELIM)
                .append(SAMPLE_VALUE)
                .append(FIELD_DELIM)
                .append(SAMPLE_KEY)
                .toString();
            final String token = encodeToToken(payload);

            assertThatThrownBy(() -> encoder.decode(token)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(MALFORMED_FRAGMENT);
        }

        @Test
        void shouldRejectEntryWithMultiCharTypeMarker() {

            final String payload = "ss" + FIELD_DELIM + SAMPLE_VALUE + FIELD_DELIM + "key";
            final String token = encodeToToken(payload);

            assertThatThrownBy(() -> encoder.decode(token)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(MALFORMED_FRAGMENT);
        }

        @Test
        void shouldRejectEntryWithEmptyKey() {

            final String payload = "s" + FIELD_DELIM + SAMPLE_VALUE + FIELD_DELIM;
            final String token = encodeToToken(payload);

            assertThatThrownBy(() -> encoder.decode(token)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing property key");
        }
    }

    /** Sample enum used to verify enum round-trip support. */
    private enum SampleStatus {

        /** Active status sample. */
        ACTIVE,

        /** Inactive status sample. */
        INACTIVE
    }
}
