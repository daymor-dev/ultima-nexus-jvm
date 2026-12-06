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

import java.time.Instant;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.SweepResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for what a scheduled sweep of a source says it did.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SweepDetailsTest {

    /** The source name. */
    private static final String NAME = "track-tags";

    /** The count of batches. */
    private static final String BATCHES = "batches";

    /** The count of rows. */
    private static final String QUEUED = "queued";

    /** Rows one sweep queued. */
    private static final int ROWS = 40;

    /** Batches one sweep offered. */
    private static final int BATCH_COUNT = 2;

    /** The moment the quota opens again. */
    private static final Instant RESUME_AT = Instant.parse("2026-11-18T00:00:00Z");

    @Test
    void shouldSayNothingIsPendingWhenNoRowLacksValue() {

        final ScheduleRunDetail detail = SweepDetails.of(SweepResult.nothingPending(NAME));

        assertThat(detail.reason()).isEqualTo(ScheduleRunDetail.Reason.NOTHING_PENDING);
        assertThat(detail.messageKey()).isEqualTo("ultima-nexus.schedule.run.nothing-pending");
        assertThat(detail.counts()).containsEntry(QUEUED, 0L).containsEntry(BATCHES, 0L);
    }

    @Test
    void shouldCountTheBatchesAndRowsWhenRowsWereQueued() {

        final ScheduleRunDetail detail
            = SweepDetails.of(new SweepResult(NAME, SweepResult.Reason.QUEUED, BATCH_COUNT, ROWS, null));

        assertThat(detail.reason()).isEqualTo(ScheduleRunDetail.Reason.COMPLETED);
        assertThat(detail.counts()).containsEntry(QUEUED, (long) ROWS).containsEntry(BATCHES, (long) BATCH_COUNT);
    }

    @Test
    void shouldSayWhenTheQuotaOpensWhenItLeavesNoRoom() {

        final ScheduleRunDetail detail
            = SweepDetails.of(new SweepResult(NAME, SweepResult.Reason.QUOTA_EXHAUSTED, 0, 0, RESUME_AT));

        assertThat(detail.reason()).isEqualTo(ScheduleRunDetail.Reason.QUOTA_EXHAUSTED);
        assertThat(detail.resumeAt()).isEqualTo(RESUME_AT);
    }
}
