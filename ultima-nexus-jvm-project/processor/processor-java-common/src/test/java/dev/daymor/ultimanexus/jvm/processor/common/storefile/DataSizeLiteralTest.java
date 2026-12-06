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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DataSizeLiteral}.
 */
class DataSizeLiteralTest {

    /** One binary kilobyte. */
    private static final long ONE_KILOBYTE = 1024L;

    /** One binary megabyte. */
    private static final long ONE_MEGABYTE = ONE_KILOBYTE * ONE_KILOBYTE;

    /** Half a binary kilobyte, to check a bare byte suffix. */
    private static final long HALF_KILOBYTE = 512L;

    /** The multiplier the ten-megabyte cases use. */
    private static final long TEN = 10L;

    /** A ten-megabyte declaration, the value the annotation's own Javadoc names. */
    private static final String TEN_MEGABYTES = "10MB";

    @Test
    @DisplayName("Should read an empty value as no declared ceiling")
    void shouldReadAnEmptyValueAsNoDeclaredCeiling() {

        assertThat(DataSizeLiteral.toBytes("")).isEqualTo(DataSizeLiteral.UNBOUNDED);
        assertThat(DataSizeLiteral.toBytes("   ")).isEqualTo(DataSizeLiteral.UNBOUNDED);
    }

    @Test
    @DisplayName("Should scale each unit by binary multiples, not decimal")
    void shouldScaleEachUnitByBinaryMultiples() {

        // Matching Spring's DataSize: a declaration of 10MB must mean the same number of bytes the
        // servlet limits would have used, or the two ceilings disagree on the same word.
        assertThat(DataSizeLiteral.toBytes(TEN_MEGABYTES)).isEqualTo(TEN * ONE_MEGABYTE);
        assertThat(DataSizeLiteral.toBytes("1KB")).isEqualTo(ONE_KILOBYTE);
        assertThat(DataSizeLiteral.toBytes("2GB")).isEqualTo(2L * ONE_KILOBYTE * ONE_MEGABYTE);
        assertThat(DataSizeLiteral.toBytes("512B")).isEqualTo(HALF_KILOBYTE);
    }

    @Test
    @DisplayName("Should read a bare number as bytes")
    void shouldReadTheBareNumberAsBytes() {

        assertThat(DataSizeLiteral.toBytes("2048")).isEqualTo(2L * ONE_KILOBYTE);
    }

    @Test
    @DisplayName("Should ignore surrounding space and case")
    void shouldIgnoreSurroundingSpaceAndCase() {

        assertThat(DataSizeLiteral.toBytes("  10mb ")).isEqualTo(TEN * ONE_MEGABYTE);
        assertThat(DataSizeLiteral.toBytes("10 MB")).isEqualTo(TEN * ONE_MEGABYTE);
    }

    @Test
    @DisplayName("Should refuse a value that is not a data size, naming what to write")
    void shouldRefuseTheValueThatIsNotSized() {

        // Raised while generating, so a typo fails the build with the declaration in hand rather than
        // the first upload at runtime.
        assertThatThrownBy(() -> DataSizeLiteral.toBytes("ten megabytes")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(TEN_MEGABYTES);
    }
}
