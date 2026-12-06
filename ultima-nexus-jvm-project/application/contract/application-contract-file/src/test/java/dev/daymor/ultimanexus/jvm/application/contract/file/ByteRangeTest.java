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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ByteRange}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("ByteRange")
class ByteRangeTest {

    /** The length of the object the ranges are resolved against. */
    private static final long TOTAL = 1_000L;

    /** The last valid offset of an object of {@link #TOTAL} bytes. */
    private static final long LAST = TOTAL - 1;

    /** An offset a hundred bytes into the object. */
    private static final long HUNDRED = 100L;

    /** The last offset of the first two hundred bytes. */
    private static final long HUNDRED_NINETY_NINE = 199L;

    /** An offset halfway into the object. */
    private static final long HALFWAY = 500L;

    /** The offset a hundred bytes before the end. */
    private static final long HUNDRED_BEFORE_END = TOTAL - HUNDRED;

    /** An offset well past the end of the object. */
    private static final long BEYOND = 5_000L;

    /** An arbitrary small offset. */
    private static final long TEN = 10L;

    @Test
    @DisplayName("resolves a closed range unchanged when it fits")
    void shouldKeepBoundsWhenClosedRangeFits() {

        final ByteRange resolved = ByteRange.of(HUNDRED, HUNDRED_NINETY_NINE).resolve(TOTAL);

        assertThat(resolved).isEqualTo(ByteRange.of(HUNDRED, HUNDRED_NINETY_NINE));
        assertThat(resolved).isNotNull();
        assertThat(resolved.length()).isEqualTo(HUNDRED);
    }

    @Test
    @DisplayName("clamps a range that overhangs the end instead of rejecting it")
    void shouldClampLastByteWhenRangeOverhangsEnd() {

        final ByteRange resolved = ByteRange.of(HUNDRED_BEFORE_END, BEYOND).resolve(TOTAL);

        assertThat(resolved).isEqualTo(ByteRange.of(HUNDRED_BEFORE_END, LAST));
    }

    @Test
    @DisplayName("resolves an open-ended range to the object's last byte")
    void shouldResolveToLastByteWhenRangeIsOpenEnded() {

        final ByteRange resolved = ByteRange.from(HALFWAY).resolve(TOTAL);

        assertThat(resolved).isEqualTo(ByteRange.of(HALFWAY, LAST));
    }

    @Test
    @DisplayName("resolves a suffix range to the object's trailing bytes")
    void shouldResolveToTrailingBytesWhenRangeIsSuffix() {

        final ByteRange resolved = ByteRange.suffix(HUNDRED).resolve(TOTAL);

        assertThat(resolved).isEqualTo(ByteRange.of(HUNDRED_BEFORE_END, LAST));
    }

    @Test
    @DisplayName("resolves a suffix longer than the object to the whole object")
    void shouldResolveToWholeObjectWhenSuffixExceedsLength() {

        final ByteRange resolved = ByteRange.suffix(BEYOND).resolve(TOTAL);

        assertThat(resolved).isEqualTo(ByteRange.of(0L, LAST));
    }

    @Test
    @DisplayName("answers null when the range starts past the object's end")
    void shouldAnswerNullWhenRangeStartsPastEnd() {

        assertThat(ByteRange.from(TOTAL).resolve(TOTAL)).isNull();
    }

    @Test
    @DisplayName("answers null for a zero-length suffix")
    void shouldAnswerNullWhenSuffixIsEmpty() {

        assertThat(ByteRange.suffix(0L).resolve(TOTAL)).isNull();
    }

    @Test
    @DisplayName("rejects a range with no bound at all")
    void shouldThrowWhenBothBoundsAreAbsent() {

        assertThatThrownBy(() -> new ByteRange(null, null)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("at least one bound");
    }

    @Test
    @DisplayName("rejects a range running backwards")
    void shouldThrowWhenRangeRunsBackwards() {

        assertThatThrownBy(() -> ByteRange.of(HALFWAY, HUNDRED)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("backwards");
    }

    @Test
    @DisplayName("rejects a negative offset")
    void shouldThrowWhenOffsetIsNegative() {

        assertThatThrownBy(() -> ByteRange.from(-1L)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("before zero");
    }

    @Test
    @DisplayName("refuses to report a length while a bound is still absent")
    void shouldThrowWhenLengthAskedOfUnresolvedRange() {

        assertThatThrownBy(() -> ByteRange.from(TEN).length()).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("resolve");
    }
}
