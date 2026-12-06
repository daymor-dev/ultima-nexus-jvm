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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the reactive stack's DSL-JSON runtime encodes and decodes the
 * {@code java.time} types of a hand-written response record, in particular
 * {@link Instant}, which the runtime alone reports as {@code Failed to find
 * serializer} (a 500 on the first request that returns it).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JavaTimeDslJsonTest {

    /** Arbitrary instant with a sub-second part. */
    private static final Instant MOMENT = Instant.parse("2026-10-11T08:15:30.123456Z");

    /** Arbitrary length of time, in minutes. */
    private static final long MINUTES = 90L;

    @Test
    @DisplayName("A record holding only an Instant round-trips")
    void shouldRoundTripInstant() {

        final DslJsonSerializer serializer = new DslJsonSerializer();

        assertThat(serializer.deserialize(serializer.serialize(new InstantOnly(MOMENT)), InstantOnly.class))
            .isEqualTo(new InstantOnly(MOMENT));
    }

    @Test
    @DisplayName("A record holding OffsetDateTime and LocalDate round-trips")
    void shouldRoundTripLocalTypes() {

        final DslJsonSerializer serializer = new DslJsonSerializer();
        final LocalTypes value
            = new LocalTypes(OffsetDateTime.of(2026, 10, 11, 8, 15, 30, 0, ZoneOffset.UTC), LocalDate.of(2026, 10, 11));

        assertThat(serializer.deserialize(serializer.serialize(value), LocalTypes.class)).isEqualTo(value);
    }

    @Test
    @DisplayName("A hand-written record holding java.time values round-trips through DSL-JSON")
    void shouldRoundTripJavaTimeValues() {

        final DslJsonSerializer serializer = new DslJsonSerializer();
        final Status status = new Status(MOMENT, OffsetDateTime.of(2026, 10, 11, 8, 15, 30, 0, ZoneOffset.UTC),
            LocalDate.of(2026, 10, 11), Duration.ofMinutes(MINUTES));

        final byte[] json = serializer.serialize(status);

        assertThat(new String(json, StandardCharsets.UTF_8)).contains("\"resetsAt\":\"2026-10-11T08:15:30.123456Z\"");
        assertThat(serializer.deserialize(json, Status.class)).isEqualTo(status);
    }

    /**
     * A hand-written response record, the shape an application declares itself.
     *
     * @param resetsAt the instant, which DSL-JSON has no converter for.
     * @param issuedAt the offset date-time.
     * @param day      the local date.
     * @param window   the duration, which DSL-JSON has no converter for.
     */
    public record Status(Instant resetsAt, OffsetDateTime issuedAt, LocalDate day, Duration window) {}

    /**
     * A record holding only an instant, the case that failed in a consuming application.
     *
     * @param at the instant.
     */
    public record InstantOnly(Instant at) {}

    /**
     * A record holding only the types DSL-JSON ships converters for.
     *
     * @param issuedAt the offset date-time.
     * @param day      the local date.
     */
    public record LocalTypes(OffsetDateTime issuedAt, LocalDate day) {}
}
