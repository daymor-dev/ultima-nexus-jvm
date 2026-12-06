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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The run-now of a sweep schedule names the batches it queued, and nothing else.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EnrichmentRunFollowerTest {

    /** The source. */
    private static final String SOURCE = "track-tags";

    /** A schedule that is not a sweep. */
    private static final String OTHER = "nightly-expiry";

    /** The schedule of a source. */
    private static final String SCHEDULE = EnrichmentSweepSchedules.PREFIX + SOURCE;

    /** When the run started. */
    private static final Instant START = Instant.parse("2026-11-18T10:00:00Z");

    /** Batches a run queued. */
    private static final long BATCHES = 3;

    /** The follower under test. */
    private final EnrichmentRunFollower follower = new EnrichmentRunFollower();

    private static ScheduleRun run(final String schedule, final long batches) {

        return ScheduleRun.succeeded(schedule, START, Duration.ofSeconds(1))
            .withDetail(ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED,
                Map.of(SweepDetails.BATCHES, batches, SweepDetails.QUEUED, batches * 2)));
    }

    @Test
    void shouldNameTheBatchesOfTheSourceSinceTheRunStarted() {

        assertThat(follower.follows(SCHEDULE, run(SCHEDULE, BATCHES)))
            .contains(new RunHandle(RunHandle.ENRICHMENT, SOURCE, START, (int) BATCHES));
    }

    @Test
    void shouldNameNothingWhenTheRunQueuedNothing() {

        assertThat(follower.follows(SCHEDULE, run(SCHEDULE, 0))).isEmpty();
    }

    @Test
    void shouldNameNothingForAnotherSchedule() {

        assertThat(follower.follows(OTHER, run(OTHER, BATCHES))).isEmpty();
    }

    @Test
    void shouldNameNothingForRunThatReportedNoDetail() {

        assertThat(follower.follows(SCHEDULE, ScheduleRun.succeeded(SCHEDULE, START, Duration.ZERO))).isEmpty();
    }
}
