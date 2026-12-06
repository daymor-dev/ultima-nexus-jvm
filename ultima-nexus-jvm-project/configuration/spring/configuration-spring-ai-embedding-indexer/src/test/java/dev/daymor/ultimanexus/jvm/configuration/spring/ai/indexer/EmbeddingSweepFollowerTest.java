/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EmbeddingSweepFollower}: which schedule runs name work to follow.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EmbeddingSweepFollowerTest {

    /** The schedule of the collection. */
    private static final String SCHEDULE = EmbeddingSweepSchedules.PREFIX + Stubs.NAME;

    /** The batches the test sweeps queue. */
    private static final int BATCHES = 3;

    /** When the run started. */
    private static final Instant STARTED = Instant.parse("2026-11-18T10:00:00Z");

    /** The follower under test. */
    private final EmbeddingSweepFollower follower = new EmbeddingSweepFollower();

    private static ScheduleRun runWith(final ScheduleRunDetail detail) {

        return ScheduleRun.succeeded(SCHEDULE, STARTED, Duration.ofSeconds(1)).withDetail(detail);
    }

    @Test
    void shouldNameTheBatchesTheSweepQueued() {

        final ScheduleRunDetail detail = ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED,
            Map.of(SweepDetails.BATCHES, (long) BATCHES, "queued", 60L));

        assertThat(follower.follows(SCHEDULE, runWith(detail)))
            .contains(new RunHandle(RunHandle.EMBEDDING, Stubs.NAME, STARTED, BATCHES));
    }

    @Test
    void shouldNameNothingWhenTheSweepQueuedNothingOrReportedNothing() {

        final ScheduleRunDetail none
            = ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, Map.of(SweepDetails.BATCHES, 0L));

        assertThat(follower.follows(SCHEDULE, runWith(none))).isEmpty();
        assertThat(follower.follows(SCHEDULE, ScheduleRun.succeeded(SCHEDULE, STARTED, Duration.ZERO))).isEmpty();
    }

    @Test
    void shouldAnswerOnlyForTheSchedulesOfTheIndexer() {

        final ScheduleRunDetail detail
            = ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, Map.of(SweepDetails.BATCHES, (long) BATCHES));

        assertThat(follower.follows("ai-enrichment-sweep:notes", runWith(detail))).isEqualTo(Optional.empty());
    }

    @Test
    void shouldCapTheBatchesAtWhatHandleFollows() {

        final ScheduleRunDetail detail
            = ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, Map.of(SweepDetails.BATCHES, 1_000_000L));

        assertThat(follower.follows(SCHEDULE, runWith(detail)).orElseThrow().batches())
            .isEqualTo(RunHandle.MAX_BATCHES);
    }
}
