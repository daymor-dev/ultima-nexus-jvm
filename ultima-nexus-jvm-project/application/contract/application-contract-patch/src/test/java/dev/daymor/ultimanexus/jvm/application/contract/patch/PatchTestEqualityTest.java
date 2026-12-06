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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PatchTestEquality}.
 *
 * <p>
 * Covers the RFC 6902 §4.6 equality semantics each helper
 * implements — numeric mathematical equivalence regardless of
 * representation, list pairwise equality, strict object key-set
 * equality, and the "fail cleanly with {@code false}" contract
 * for wire values that cannot be coerced (enum strings, malformed
 * UUIDs, non-numeric strings on numeric targets).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchTestEqualityTest {

    /** Canonical UUID literal reused across the UUID equality tests. */
    private static final String UUID_TEXT = "123e4567-e89b-12d3-a456-426614174000";

    /** Decimal literal whose mathematical value matches an integer 1, asserted by numericEqual. */
    private static final String SCALED_ONE = "1.00";

    /** Sample string repeated in stringEqual tests. */
    private static final String ALPHA = "alpha";

    /** Sample enum constant name reused across the enum equality tests. */
    private static final String ACTIVE_NAME = "ACTIVE";

    /** Embeddable field name reused across the strict-key tests. */
    private static final String CITY_FIELD = "city";

    /** Embeddable field name reused across the strict-key tests. */
    private static final String ZIP_FIELD = "zip";

    /** Sample postal code reused across the strict-key tests. */
    private static final String ZIP_VALUE = "10001";

    @Nested
    class NumericEqual {

        @Test
        void shouldReturnTrueWhenIntAndBigDecimalRepresentSameMathematicalValue() {

            // Arrange
            final BigDecimal typed = new BigDecimal(SCALED_ONE);
            final int wire = 1;

            // Act
            final boolean result = PatchTestEquality.numericEqual(typed, wire);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldReturnTrueWhenLongAndIntegerHaveSameValue() {

            // Arrange + Act
            final boolean result = PatchTestEquality.numericEqual(42L, 42);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldReturnFalseWhenValuesDiffer() {

            // Arrange + Act
            final boolean result = PatchTestEquality.numericEqual(BigDecimal.ONE, 2);

            // Assert
            assertThat(result).isFalse();
        }

        @Test
        void shouldReturnTrueWhenBothNull() {

            // Arrange + Act
            final boolean result = PatchTestEquality.numericEqual(null, null);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldReturnFalseWhenOnlyOneNull() {

            // Arrange + Act
            final boolean result = PatchTestEquality.numericEqual(BigDecimal.ZERO, null);

            // Assert
            assertThat(result).isFalse();
        }

        @Test
        void shouldReturnFalseWhenWireIsNotCoercibleToNumber() {

            // Arrange + Act
            final boolean result = PatchTestEquality.numericEqual(1, "not-a-number");

            // Assert
            assertThat(result).isFalse();
        }
    }

    @Nested
    class StringEqual {

        @Test
        void shouldReturnTrueOnExactMatch() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.stringEqual(ALPHA, ALPHA)).isTrue();
        }

        @Test
        void shouldReturnFalseOnCaseDifference() {

            // RFC 6902 §4.6 string equality is case-sensitive
            assertThat(PatchTestEquality.stringEqual(ACTIVE_NAME, "active")).isFalse();
        }

        @Test
        void shouldReturnTrueWhenBothNull() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.stringEqual(null, null)).isTrue();
        }

        @Test
        void shouldReturnFalseWhenWireIsNonString() {

            // toStringValue forces toString — Integer.toString(1) != ALPHA
            assertThat(PatchTestEquality.stringEqual(ALPHA, 1)).isFalse();
        }
    }

    @Nested
    class BooleanEqual {

        @Test
        void shouldReturnTrueWhenBothTrue() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.booleanEqual(Boolean.TRUE, Boolean.TRUE)).isTrue();
        }

        @Test
        void shouldReturnTrueWhenWireIsCaseInsensitiveString() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.booleanEqual(Boolean.FALSE, "FALSE")).isTrue();
        }

        @Test
        void shouldReturnFalseWhenWireIsNotBoolean() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.booleanEqual(Boolean.TRUE, "yes")).isFalse();
        }
    }

    @Nested
    class UuidEqual {

        @Test
        void shouldReturnTrueWhenWireIsParseableUuid() {

            // Arrange
            final UUID typed = UUID.fromString(UUID_TEXT);

            // Act + Assert
            assertThat(PatchTestEquality.uuidEqual(typed, UUID_TEXT)).isTrue();
        }

        @Test
        void shouldReturnFalseWhenWireIsMalformedUuid() {

            // Arrange
            final UUID typed = UUID.fromString(UUID_TEXT);

            // Act + Assert
            assertThat(PatchTestEquality.uuidEqual(typed, "not-a-uuid")).isFalse();
        }
    }

    @Nested
    class EnumEqual {

        @Test
        void shouldReturnTrueWhenWireMatchesConstant() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.enumEqual(Status.class, Status.ACTIVE, ACTIVE_NAME)).isTrue();
        }

        @Test
        void shouldReturnFalseWhenWireDoesNotMatchAnyConstant() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.enumEqual(Status.class, Status.ACTIVE, "UNKNOWN")).isFalse();
        }

        @Test
        void shouldReturnTrueWhenBothNull() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.enumEqual(Status.class, null, null)).isTrue();
        }
    }

    @Nested
    class ListEqual {

        @Test
        void shouldReturnTrueOnPairwiseEqualLists() {

            // Arrange
            final List<String> typed = List.of("a", "b");
            final List<String> wire = List.of("a", "b");

            // Act + Assert
            assertThat(PatchTestEquality.listEqual(typed, wire, PatchTestEquality::stringEqual)).isTrue();
        }

        @Test
        void shouldReturnFalseOnDifferentLengths() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.listEqual(List.of("a", "b"), List.of("a"), PatchTestEquality::stringEqual))
                .isFalse();
        }

        @Test
        void shouldReturnFalseWhenWireIsNotList() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.listEqual(List.of("a"), "not-a-list", PatchTestEquality::stringEqual))
                .isFalse();
        }

        @Test
        void shouldReturnFalseOnPairwiseMismatch() {

            // Arrange + Act + Assert
            assertThat(
                PatchTestEquality.listEqual(List.of("a", "b"), List.of("a", "c"), PatchTestEquality::stringEqual))
                .isFalse();
        }

        @Test
        void shouldReturnTrueOnEmptyLists() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.listEqual(List.of(), List.of(), PatchTestEquality::stringEqual)).isTrue();
        }

        @Test
        void shouldReturnTrueWhenBothNull() {

            // Arrange + Act + Assert
            assertThat(PatchTestEquality.listEqual(null, null, PatchTestEquality::stringEqual)).isTrue();
        }
    }

    @Nested
    class MapKeySetEqualUnderStrict {

        @Test
        void shouldReturnTrueWhenWireKeysMatchKnownFields() {

            // Arrange
            final Map<String, Object> wire = new LinkedHashMap<>();
            wire.put(CITY_FIELD, "NYC");
            wire.put(ZIP_FIELD, ZIP_VALUE);
            final Set<String> known = Set.of(CITY_FIELD, ZIP_FIELD);

            // Act + Assert
            assertThat(PatchTestEquality.mapKeySetEqualUnderStrict(wire, known)).isTrue();
        }

        @Test
        void shouldReturnFalseWhenWireHasExtraKey() {

            // Arrange
            final Map<String, Object> wire = new LinkedHashMap<>();
            wire.put(CITY_FIELD, "NYC");
            wire.put(ZIP_FIELD, ZIP_VALUE);
            wire.put("country", "US");
            final Set<String> known = Set.of(CITY_FIELD, ZIP_FIELD);

            // Act + Assert
            assertThat(PatchTestEquality.mapKeySetEqualUnderStrict(wire, known)).isFalse();
        }

        @Test
        void shouldReturnFalseWhenWireMissesKey() {

            // Arrange
            final Map<String, Object> wire = new LinkedHashMap<>();
            wire.put(CITY_FIELD, "NYC");
            final Set<String> known = Set.of(CITY_FIELD, ZIP_FIELD);

            // Act + Assert
            assertThat(PatchTestEquality.mapKeySetEqualUnderStrict(wire, known)).isFalse();
        }
    }

    /**
     * Sample enum used by {@link EnumEqual} to exercise the
     * generic {@link PatchTestEquality#enumEqual} helper.
     */
    private enum Status {

        /** Sample constant matched by the enum equality tests. */
        ACTIVE,

        /** Sample constant; not currently asserted but kept for realism. */
        INACTIVE
    }
}
