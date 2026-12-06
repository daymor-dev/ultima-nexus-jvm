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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link JsonPointers}.
 *
 * <p>
 * Covers RFC 6901 segment decoding (root, single, nested, escaped),
 * RFC 6902 array-index parsing (existing index, append, bounds,
 * invalid tokens), and round-trip {@link JsonPointers#escape(String)}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JsonPointersTest {

    /** A list-size sentinel used by the array-index tests. */
    private static final int LIST_SIZE = 5;

    /** Substring asserted by the negative-decimal-token tests. */
    private static final String NON_NEGATIVE_DECIMAL_MESSAGE = "non-negative decimal";

    /** Substring asserted by the bounds-violation tests. */
    private static final String OUT_OF_BOUNDS_MESSAGE = "out of bounds";

    /** Substring asserted by the leading-zero rejection tests. */
    private static final String LEADING_ZEROS_MESSAGE = "leading zeros";

    /** Field name reused as both a path segment and an expected segment value. */
    private static final String NAME_FIELD = "name";

    /** In-bounds index used by {@link ParseArrayIndexAllowAppendTests#shouldAcceptInBoundsIndex()}. */
    private static final int IN_BOUNDS_INDEX = 3;

    @Nested
    class SegmentsTests {

        @Test
        void shouldReturnEmptyArrayForRootPointer() {

            assertThat(JsonPointers.segments("")).isEmpty();
        }

        @Test
        void shouldReturnSingleSegmentForTopLevelField() {

            assertThat(JsonPointers.segments("/" + NAME_FIELD)).containsExactly(NAME_FIELD);
        }

        @Test
        void shouldReturnNestedSegmentsForDeepPath() {

            assertThat(JsonPointers.segments("/address/city")).containsExactly("address", "city");
        }

        @Test
        void shouldUnescapeSlashAsTilde1() {

            assertThat(JsonPointers.segments("/a~1b")).containsExactly("a/b");
        }

        @Test
        void shouldUnescapeTildeAsTilde0() {

            assertThat(JsonPointers.segments("/a~0b")).containsExactly("a~b");
        }

        @Test
        void shouldUnescapeRfcOrderTilde1FirstThenTilde0() {

            // RFC 6901: ~01 must decode to ~1, NOT to / (i.e. ~1 unescape happens first, then ~0)
            assertThat(JsonPointers.segments("/~01")).containsExactly("~1");
        }

        @Test
        void shouldPreserveEmptyTokenBetweenSlashes() {

            assertThat(JsonPointers.segments("/a//b")).containsExactly("a", "", "b");
        }

        @Test
        void shouldThrowWhenPointerDoesNotStartWithSlash() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.segments(NAME_FIELD))
                .withMessageContaining("must start with '/'");
        }
    }

    @Nested
    class ParseArrayIndexExistingTests {

        @Test
        void shouldReturnNumericIndexInBounds() {

            assertThat(JsonPointers.parseArrayIndexExisting("2", LIST_SIZE)).isEqualTo(2);
        }

        @Test
        void shouldRejectIndexEqualToListSize() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("5", LIST_SIZE))
                .withMessageContaining(OUT_OF_BOUNDS_MESSAGE);
        }

        @Test
        void shouldRejectAppendToken() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("-", LIST_SIZE))
                .withMessageContaining(NON_NEGATIVE_DECIMAL_MESSAGE);
        }

        @Test
        void shouldRejectLeadingZeros() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("01", LIST_SIZE))
                .withMessageContaining(LEADING_ZEROS_MESSAGE);
        }

        @Test
        void shouldRejectNonNumericToken() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("abc", LIST_SIZE))
                .withMessageContaining(NON_NEGATIVE_DECIMAL_MESSAGE);
        }

        @Test
        void shouldRejectEmptyToken() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("", LIST_SIZE))
                .withMessageContaining("must not be empty");
        }

        @Test
        void shouldRejectDoubleZero() {

            // RFC 6901 ABNF: array-index = %x30 / ( %x31-39 *(%x30-39) ) — "00" has a leading zero
            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("00", LIST_SIZE))
                .withMessageContaining(LEADING_ZEROS_MESSAGE);
        }

        @Test
        void shouldRejectMixedDigitsAndLetters() {

            // Cautionary CVE-2025-57052: cJSON parsed "0A" as 10 — strict ABNF rejects.
            // The leading-zero check fires before the non-digit check; either rejection is RFC-compliant.
            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("0A", LIST_SIZE));
        }

        @Test
        void shouldRejectMixedDigitsAndLettersAfterFirst() {

            // Without the leading-zero shortcut, the non-digit check is the failure mode
            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("1A", LIST_SIZE))
                .withMessageContaining(NON_NEGATIVE_DECIMAL_MESSAGE);
        }

        @Test
        void shouldRejectPlusPrefix() {

            // RFC 6901 ABNF only allows %x30-%x39 — '+' is rejected
            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("+1", LIST_SIZE))
                .withMessageContaining(NON_NEGATIVE_DECIMAL_MESSAGE);
        }

        @Test
        void shouldRejectNegativeIndex() {

            // RFC 6901 ABNF only allows %x30-%x39 — '-' character (other than the lone "-" append token) is rejected
            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexExisting("-1", LIST_SIZE))
                .withMessageContaining(NON_NEGATIVE_DECIMAL_MESSAGE);
        }
    }

    @Nested
    class ParseArrayIndexAllowAppendTests {

        @Test
        void shouldReturnListSizeForAppendToken() {

            assertThat(JsonPointers.parseArrayIndexAllowAppend("-", LIST_SIZE)).isEqualTo(LIST_SIZE);
        }

        @Test
        void shouldAcceptIndexEqualToListSize() {

            assertThat(JsonPointers.parseArrayIndexAllowAppend("5", LIST_SIZE)).isEqualTo(LIST_SIZE);
        }

        @Test
        void shouldAcceptInBoundsIndex() {

            assertThat(JsonPointers.parseArrayIndexAllowAppend(Integer.toString(IN_BOUNDS_INDEX), LIST_SIZE))
                .isEqualTo(IN_BOUNDS_INDEX);
        }

        @Test
        void shouldRejectIndexAboveListSize() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexAllowAppend("6", LIST_SIZE))
                .withMessageContaining(OUT_OF_BOUNDS_MESSAGE);
        }

        @Test
        void shouldRejectLeadingZerosInAppendMode() {

            // The append mode honours the same RFC 6901 ABNF as parseArrayIndexExisting
            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexAllowAppend("01", LIST_SIZE))
                .withMessageContaining(LEADING_ZEROS_MESSAGE);
        }

        @Test
        void shouldRejectMixedDigitsAndLettersInAppendMode() {

            // The leading-zero check fires first; either rejection is RFC-compliant
            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexAllowAppend("0A", LIST_SIZE));
        }

        @Test
        void shouldRejectMixedDigitsAndLettersAfterFirstInAppendMode() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexAllowAppend("1A", LIST_SIZE))
                .withMessageContaining(NON_NEGATIVE_DECIMAL_MESSAGE);
        }

        @Test
        void shouldRejectNegativeIndexInAppendMode() {

            // The lone "-" is the append literal; "-1" is a malformed numeric token
            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> JsonPointers.parseArrayIndexAllowAppend("-1", LIST_SIZE))
                .withMessageContaining(NON_NEGATIVE_DECIMAL_MESSAGE);
        }
    }

    @Nested
    class EscapeTests {

        @Test
        void shouldEscapeTildeBeforeSlashRfcOrder() {

            // RFC order: ~ → ~0 first, then / → ~1 (so a literal ~ then / becomes ~0~1, NOT ~01)
            assertThat(JsonPointers.escape("a~/b")).isEqualTo("a~0~1b");
        }

        @Test
        void shouldRoundTripThroughSegmentsAndEscape() {

            final String token = "complex/key~with/special";
            final String escaped = JsonPointers.escape(token);
            final String[] decoded = JsonPointers.segments("/" + escaped);
            assertThat(decoded).containsExactly(token);
        }
    }
}
