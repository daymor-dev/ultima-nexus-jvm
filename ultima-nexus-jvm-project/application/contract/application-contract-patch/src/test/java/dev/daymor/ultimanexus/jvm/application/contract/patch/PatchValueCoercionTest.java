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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link PatchValueCoercion}.
 *
 * <p>
 * Covers every {@code to*} method against the input shapes that the
 * supported HTTP-edge deserializers (Jackson, DSL-JSON) can produce
 * for a given target Java type — strings for UUID / temporal /
 * enums, both Integer and Long for numeric tokens, raw target-typed
 * instances (idempotence), and {@code null} preservation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchValueCoercionTest {

    /** Canonical UUID literal reused across the UUID coercion tests. */
    private static final String UUID_TEXT = "123e4567-e89b-12d3-a456-426614174000";

    /** Canonical ISO-8601 instant literal. */
    private static final String INSTANT_TEXT = "2026-05-06T12:34:56Z";

    /** Canonical ISO-8601 local-date literal. */
    private static final String LOCAL_DATE_TEXT = "2026-05-06";

    /** Canonical ISO-8601 local-date-time literal. */
    private static final String LOCAL_DATE_TIME_TEXT = "2026-05-06T12:34:56";

    /** Canonical ISO-8601 offset-date-time literal. */
    private static final String OFFSET_DATE_TIME_TEXT = "2026-05-06T12:34:56+02:00";

    /** Decimal literal that can be parsed exactly as both BigDecimal and Double. */
    private static final String BIG_DECIMAL_TEXT = "1234.5678";

    /**
     * Big-integer literal exceeding {@code long} range, used to assert {@link BigInteger} is preserved without
     * overflow.
     */
    private static final String BIG_INTEGER_TEXT = "12345678901234567890";

    /** Boxed long sentinel used across numeric coercion tests. */
    private static final long LONG_SENTINEL = 42L;

    /** Boxed integer sentinel used across numeric coercion tests. */
    private static final int INT_SENTINEL = 42;

    /** Sample text reused by the {@link ToStringValueTests}. */
    private static final String HELLO_TEXT = "hello";

    @Nested
    class ToUuidTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toUuid(null)).isNull();
        }

        @Test
        void shouldReturnSameInstanceWhenInputIsUuid() {

            final UUID id = UUID.fromString(UUID_TEXT);
            assertThat(PatchValueCoercion.toUuid(id)).isSameAs(id);
        }

        @Test
        void shouldParseUuidFromString() {

            assertThat(PatchValueCoercion.toUuid(UUID_TEXT)).isEqualTo(UUID.fromString(UUID_TEXT));
        }

        @Test
        void shouldThrowOnUnparseableString() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> PatchValueCoercion.toUuid("not-a-uuid"));
        }

        @Test
        void shouldThrowOnUnsupportedType() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> PatchValueCoercion.toUuid(LONG_SENTINEL));
        }
    }

    @Nested
    class ToInstantTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toInstant(null)).isNull();
        }

        @Test
        void shouldReturnSameInstantInstance() {

            final Instant now = Instant.parse(INSTANT_TEXT);
            assertThat(PatchValueCoercion.toInstant(now)).isSameAs(now);
        }

        @Test
        void shouldParseInstantFromString() {

            assertThat(PatchValueCoercion.toInstant(INSTANT_TEXT)).isEqualTo(Instant.parse(INSTANT_TEXT));
        }

        @Test
        void shouldThrowOnUnparseableString() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> PatchValueCoercion.toInstant("not-a-timestamp"));
        }
    }

    @Nested
    class ToLocalDateTests {

        @Test
        void shouldParseLocalDateFromString() {

            assertThat(PatchValueCoercion.toLocalDate(LOCAL_DATE_TEXT)).isEqualTo(LocalDate.parse(LOCAL_DATE_TEXT));
        }

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toLocalDate(null)).isNull();
        }
    }

    @Nested
    class ToLocalDateTimeTests {

        @Test
        void shouldParseLocalDateTimeFromString() {

            assertThat(PatchValueCoercion.toLocalDateTime(LOCAL_DATE_TIME_TEXT))
                .isEqualTo(LocalDateTime.parse(LOCAL_DATE_TIME_TEXT));
        }
    }

    @Nested
    class ToOffsetDateTimeTests {

        @Test
        void shouldParseOffsetDateTimeFromString() {

            assertThat(PatchValueCoercion.toOffsetDateTime(OFFSET_DATE_TIME_TEXT))
                .isEqualTo(OffsetDateTime.parse(OFFSET_DATE_TIME_TEXT));
        }
    }

    @Nested
    class ToEnumTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toEnum(SampleStatus.class, null)).isNull();
        }

        @Test
        void shouldReturnSameEnumWhenInputIsEnum() {

            assertThat(PatchValueCoercion.toEnum(SampleStatus.class, SampleStatus.ACTIVE))
                .isEqualTo(SampleStatus.ACTIVE);
        }

        @Test
        void shouldResolveEnumByName() {

            assertThat(PatchValueCoercion.toEnum(SampleStatus.class, "ACTIVE")).isEqualTo(SampleStatus.ACTIVE);
        }

        @Test
        void shouldThrowOnUnknownEnumName() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> PatchValueCoercion.toEnum(SampleStatus.class, "NOT_A_STATUS"));
        }
    }

    @Nested
    class ToBigDecimalTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toBigDecimal(null)).isNull();
        }

        @Test
        void shouldReturnSameBigDecimalInstance() {

            final BigDecimal value = new BigDecimal(BIG_DECIMAL_TEXT);
            assertThat(PatchValueCoercion.toBigDecimal(value)).isSameAs(value);
        }

        @Test
        void shouldCoerceFromBigInteger() {

            final BigInteger value = new BigInteger(BIG_INTEGER_TEXT);
            assertThat(PatchValueCoercion.toBigDecimal(value)).isEqualByComparingTo(new BigDecimal(value));
        }

        @Test
        void shouldCoerceFromLongUnderDslJson() {

            assertThat(PatchValueCoercion.toBigDecimal(LONG_SENTINEL))
                .isEqualByComparingTo(BigDecimal.valueOf(LONG_SENTINEL));
        }

        @Test
        void shouldCoerceFromIntegerUnderJackson() {

            assertThat(PatchValueCoercion.toBigDecimal(INT_SENTINEL))
                .isEqualByComparingTo(BigDecimal.valueOf(INT_SENTINEL));
        }

        @Test
        void shouldCoerceFromString() {

            assertThat(PatchValueCoercion.toBigDecimal(BIG_DECIMAL_TEXT))
                .isEqualByComparingTo(new BigDecimal(BIG_DECIMAL_TEXT));
        }
    }

    @Nested
    class ToBigIntegerTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toBigInteger(null)).isNull();
        }

        @Test
        void shouldCoerceFromString() {

            assertThat(PatchValueCoercion.toBigInteger(BIG_INTEGER_TEXT)).isEqualTo(new BigInteger(BIG_INTEGER_TEXT));
        }

        @Test
        void shouldCoerceFromLongUnderDslJson() {

            assertThat(PatchValueCoercion.toBigInteger(LONG_SENTINEL)).isEqualTo(BigInteger.valueOf(LONG_SENTINEL));
        }
    }

    @Nested
    class ToLongValueTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toLongValue(null)).isNull();
        }

        @Test
        void shouldReturnSameLongInstance() {

            assertThat(PatchValueCoercion.toLongValue(LONG_SENTINEL)).isEqualTo(LONG_SENTINEL);
        }

        @Test
        void shouldCoerceFromIntegerUnderJackson() {

            assertThat(PatchValueCoercion.toLongValue(INT_SENTINEL)).isEqualTo((long) INT_SENTINEL);
        }

        @Test
        void shouldCoerceFromString() {

            assertThat(PatchValueCoercion.toLongValue("42")).isEqualTo(LONG_SENTINEL);
        }
    }

    @Nested
    class ToIntValueTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toIntValue(null)).isNull();
        }

        @Test
        void shouldReturnSameIntInstance() {

            assertThat(PatchValueCoercion.toIntValue(INT_SENTINEL)).isEqualTo(INT_SENTINEL);
        }

        @Test
        void shouldCoerceFromLongUnderDslJsonWhenInRange() {

            assertThat(PatchValueCoercion.toIntValue(LONG_SENTINEL)).isEqualTo(INT_SENTINEL);
        }

        @Test
        void shouldThrowOnLongOverflow() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> PatchValueCoercion.toIntValue(Integer.MAX_VALUE + 1L));
        }
    }

    @Nested
    class ToDoubleValueTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toDoubleValue(null)).isNull();
        }

        @Test
        void shouldCoerceFromInteger() {

            assertThat(PatchValueCoercion.toDoubleValue(INT_SENTINEL)).isEqualTo((double) INT_SENTINEL);
        }

        @Test
        void shouldCoerceFromString() {

            assertThat(PatchValueCoercion.toDoubleValue(BIG_DECIMAL_TEXT))
                .isEqualTo(Double.parseDouble(BIG_DECIMAL_TEXT));
        }
    }

    @Nested
    class ToBooleanValueTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toBooleanValue(null)).isNull();
        }

        @Test
        void shouldReturnSameBooleanInstance() {

            assertThat(PatchValueCoercion.toBooleanValue(Boolean.TRUE)).isTrue();
        }

        @Test
        void shouldCoerceFromString() {

            assertThat(PatchValueCoercion.toBooleanValue("true")).isTrue();
            assertThat(PatchValueCoercion.toBooleanValue("FALSE")).isFalse();
        }

        @Test
        void shouldThrowOnUnparseableString() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> PatchValueCoercion.toBooleanValue("yes"));
        }
    }

    @Nested
    class ToStringValueTests {

        @Test
        void shouldReturnNullWhenInputNull() {

            assertThat(PatchValueCoercion.toStringValue(null)).isNull();
        }

        @Test
        void shouldReturnSameStringInstance() {

            assertThat(PatchValueCoercion.toStringValue(HELLO_TEXT)).isSameAs(HELLO_TEXT);
        }

        @Test
        void shouldCoerceCharSequenceToString() {

            final StringBuilder builder = new StringBuilder(HELLO_TEXT);
            assertThat(PatchValueCoercion.toStringValue(builder)).isEqualTo(HELLO_TEXT);
        }

        @Test
        void shouldFallBackToObjectToString() {

            assertThat(PatchValueCoercion.toStringValue(LONG_SENTINEL)).isEqualTo("42");
        }
    }

    private enum SampleStatus {

        /** First sample value used to assert successful name lookup. */
        ACTIVE,

        /** Second sample value (unused) so the enum has more than one constant. */
        INACTIVE
    }
}
