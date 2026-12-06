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

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WritePreconditions}: RFC 9110 sections 13.1.4 and 13.2.2 say a recipient ignores
 * {@code If-Unmodified-Since} when the request has {@code If-Match}, and evaluates {@code If-Match} first.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WritePreconditionsTest {

    /** The instant the stored row was last modified. */
    private static final Instant FIXED = Instant.parse("2026-05-09T12:00:00Z");

    /** RFC 1123 representation of {@link #FIXED}. */
    private static final String FIXED_HTTP_DATE
        = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.ofInstant(FIXED, ZoneOffset.UTC));

    /** A strong ETag matching the stored version. */
    private static final String TAG_FIVE = "\"5\"";

    /** A strong ETag that does not match the stored version. */
    private static final String TAG_THREE = "\"3\"";

    /** The stored version. */
    private static final long VERSION_FIVE = 5L;

    /** One minute, the margin by which the stored instant is moved either side of the date. */
    private static final long MINUTE = 60L;

    /** A date header value that is not an HTTP-date. */
    private static final String MALFORMED_HTTP_DATE = "not a date";

    @Test
    void shouldPassWhenNeitherHeaderIsPresent() {

        assertThat(WritePreconditions.passes(null, VERSION_FIVE, null, FIXED)).isTrue();
    }

    @Test
    void shouldDecideByIfMatchAloneWhenBothHeadersArePresentAndTheTagMatches() {

        final Instant modifiedAfterTheDate = FIXED.plusSeconds(3600);

        assertThat(WritePreconditions.passes(TAG_FIVE, VERSION_FIVE, FIXED_HTTP_DATE, modifiedAfterTheDate))
            .as("a stale If-Unmodified-Since is ignored once If-Match is present and holds")
            .isTrue();
    }

    @Test
    void shouldFailByIfMatchAloneWhenBothHeadersArePresentAndTheTagIsStale() {

        final Instant modifiedBeforeTheDate = FIXED.minusSeconds(3600);

        assertThat(WritePreconditions.passes(TAG_THREE, VERSION_FIVE, FIXED_HTTP_DATE, modifiedBeforeTheDate))
            .as("a fresh If-Unmodified-Since cannot rescue a stale If-Match")
            .isFalse();
    }

    @Test
    void shouldIgnoreMalformedDateWhenIfMatchIsPresent() {

        assertThat(WritePreconditions.passes(TAG_FIVE, VERSION_FIVE, MALFORMED_HTTP_DATE, FIXED)).isTrue();
    }

    @Test
    void shouldDecideByIfUnmodifiedSinceWhenIfMatchIsAbsent() {

        assertThat(WritePreconditions.passes(null, VERSION_FIVE, FIXED_HTTP_DATE, FIXED.plusSeconds(MINUTE))).isFalse();
        assertThat(WritePreconditions.passes("  ", VERSION_FIVE, FIXED_HTTP_DATE, FIXED.minusSeconds(MINUTE))).isTrue();
    }

    @Test
    void shouldFailClosedOnMalformedDateWhenIfMatchIsAbsent() {

        assertThat(WritePreconditions.passes(null, VERSION_FIVE, MALFORMED_HTTP_DATE, FIXED)).isFalse();
    }

    @Test
    void shouldDropIfUnmodifiedSinceFromTheEffectiveHeadersWhenIfMatchIsPresent() {

        assertThat(WritePreconditions.ifUnmodifiedSinceFor(TAG_FIVE, FIXED_HTTP_DATE)).isNull();
        assertThat(WritePreconditions.ifUnmodifiedSinceFor("*", FIXED_HTTP_DATE)).isNull();
        assertThat(WritePreconditions.ifUnmodifiedSinceFor(null, FIXED_HTTP_DATE)).isEqualTo(FIXED_HTTP_DATE);
        assertThat(WritePreconditions.ifUnmodifiedSinceFor("   ", FIXED_HTTP_DATE)).isEqualTo(FIXED_HTTP_DATE);
    }
}
