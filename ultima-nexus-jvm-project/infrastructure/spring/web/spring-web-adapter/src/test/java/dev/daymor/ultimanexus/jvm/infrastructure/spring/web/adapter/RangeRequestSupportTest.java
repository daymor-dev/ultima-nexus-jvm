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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.exception.RangeNotSatisfiableException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RangeRequestSupport}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("RangeRequestSupport")
class RangeRequestSupportTest {

    /** The length of the object the headers are resolved against. */
    private static final long TOTAL = 1_000L;

    /** A range header asking for bytes the object does not have. */
    private static final String BEYOND_END = "bytes=5000-6000";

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

    /** The last offset of the first hundred bytes. */
    private static final long NINETY_NINE = HUNDRED - 1;

    @Test
    @DisplayName("resolves a closed range header")
    void shouldResolveClosedRangeHeader() {

        assertThat(RangeRequestSupport.resolve("bytes=100-199", TOTAL))
            .isEqualTo(ByteRange.of(HUNDRED, HUNDRED_NINETY_NINE));
    }

    @Test
    @DisplayName("resolves an open-ended range header to the last byte")
    void shouldResolveOpenEndedRangeHeader() {

        assertThat(RangeRequestSupport.resolve("bytes=500-", TOTAL)).isEqualTo(ByteRange.of(HALFWAY, LAST));
    }

    @Test
    @DisplayName("resolves a suffix range header to the trailing bytes")
    void shouldResolveSuffixRangeHeader() {

        assertThat(RangeRequestSupport.resolve("bytes=-100", TOTAL)).isEqualTo(ByteRange.of(HUNDRED_BEFORE_END, LAST));
    }

    @Test
    @DisplayName("clamps a range header that overhangs the object's end")
    void shouldClampRangeHeaderOverhangingEnd() {

        assertThat(RangeRequestSupport.resolve("bytes=900-5000", TOTAL))
            .isEqualTo(ByteRange.of(HUNDRED_BEFORE_END, LAST));
    }

    @Test
    @DisplayName("honours only the first range of a multi-range header")
    void shouldHonourFirstRangeWhenHeaderCarriesSeveral() {

        assertThat(RangeRequestSupport.resolve("bytes=0-99,200-299", TOTAL)).isEqualTo(ByteRange.of(0L, NINETY_NINE));
    }

    @Test
    @DisplayName("sends the whole object when no range header is present")
    void shouldAnswerNullWhenHeaderIsAbsent() {

        assertThat(RangeRequestSupport.resolve(null, TOTAL)).isNull();
    }

    @Test
    @DisplayName("ignores a malformed range header rather than rejecting the request")
    void shouldAnswerNullWhenHeaderIsMalformed() {

        assertThat(RangeRequestSupport.resolve("bytes=not-a-range", TOTAL)).isNull();
        assertThat(RangeRequestSupport.resolve("furlongs=0-10", TOTAL)).isNull();
    }

    @Test
    @DisplayName("rejects a range that starts past the object's end")
    void shouldThrowWhenRangeStartsPastEnd() {

        assertThatThrownBy(() -> RangeRequestSupport.resolve(BEYOND_END, TOTAL))
            .isInstanceOf(RangeNotSatisfiableException.class)
            .hasMessageContaining("outside the object");
    }

    @Test
    @DisplayName("carries the object's length on the unsatisfiable-range failure")
    void shouldCarryTotalLengthWhenRangeIsUnsatisfiable() {

        assertThatThrownBy(() -> RangeRequestSupport.resolve(BEYOND_END, TOTAL))
            .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.type(RangeNotSatisfiableException.class))
            .satisfies(exception -> assertThat(exception.getTotalLength()).isEqualTo(TOTAL));
    }

    @Test
    @DisplayName("builds the Content-Range header of a partial response")
    void shouldBuildContentRangeForPartialResponse() {

        assertThat(RangeRequestSupport.contentRange(ByteRange.of(HUNDRED, HUNDRED_NINETY_NINE), TOTAL))
            .isEqualTo("bytes 100-199/1000");
    }

    @Test
    @DisplayName("builds the Content-Range header of a 416 response")
    void shouldBuildContentRangeForUnsatisfiedResponse() {

        assertThat(RangeRequestSupport.unsatisfiedContentRange(TOTAL)).isEqualTo("bytes */1000");
    }
}
