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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BoundedInputStream}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("BoundedInputStream")
class BoundedInputStreamTest {

    /** The bytes every test reads through the bounded stream. */
    private static final String CONTENT = "abcdefghij";

    /** A limit shorter than the source. */
    private static final long SHORT_LIMIT = 4L;

    /** A limit longer than the source. */
    private static final long LONG_LIMIT = 100L;

    /** A limit of three bytes. */
    private static final long THREE = 3L;

    /** A limit of two bytes. */
    private static final long TWO = 2L;

    private static InputStream source() {

        return new ByteArrayInputStream(CONTENT.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("stops at the limit rather than at the end of the source")
    void shouldStopAtLimitWhenSourceIsLonger() throws IOException {

        try (InputStream bounded = new BoundedInputStream(source(), SHORT_LIMIT)) {

            assertThat(new String(bounded.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("abcd");
        }
    }

    @Test
    @DisplayName("stops at the end when the source is shorter than the limit")
    void shouldStopAtSourceEndWhenLimitIsLonger() throws IOException {

        try (InputStream bounded = new BoundedInputStream(source(), LONG_LIMIT)) {

            assertThat(new String(bounded.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo(CONTENT);
        }
    }

    @Test
    @DisplayName("reports the end immediately for a zero limit")
    void shouldReportEndWhenLimitIsZero() throws IOException {

        try (InputStream bounded = new BoundedInputStream(source(), 0L)) {

            assertThat(bounded.read()).isEqualTo(-1);
            assertThat(bounded.readAllBytes()).isEmpty();
        }
    }

    @Test
    @DisplayName("counts single-byte reads against the limit")
    void shouldCountSingleByteReadsAgainstLimit() throws IOException {

        try (InputStream bounded = new BoundedInputStream(source(), TWO)) {

            assertThat(bounded.read()).isEqualTo('a');
            assertThat(bounded.read()).isEqualTo('b');
            assertThat(bounded.read()).isEqualTo(-1);
        }
    }

    @Test
    @DisplayName("never skips past the limit")
    void shouldNotSkipPastLimit() throws IOException {

        try (InputStream bounded = new BoundedInputStream(source(), THREE)) {

            assertThat(bounded.skip(LONG_LIMIT)).isEqualTo(THREE);
            assertThat(bounded.read()).isEqualTo(-1);
        }
    }

    @Test
    @DisplayName("caps the available count at the limit")
    void shouldCapAvailableAtLimit() throws IOException {

        try (InputStream bounded = new BoundedInputStream(source(), THREE)) {

            assertThat(bounded.available()).isEqualTo((int) THREE);
        }
    }

    @Test
    @DisplayName("reads a range from the middle when the source is positioned first")
    void shouldReadMiddleRangeWhenSourceIsPositioned() throws IOException {

        try (InputStream positioned = source()) {

            positioned.skipNBytes(THREE);

            try (InputStream bounded = new BoundedInputStream(positioned, SHORT_LIMIT)) {

                assertThat(new String(bounded.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("defg");
            }
        }
    }
}
