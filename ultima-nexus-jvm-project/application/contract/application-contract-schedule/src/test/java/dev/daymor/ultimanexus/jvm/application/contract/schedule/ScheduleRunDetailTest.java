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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ScheduleRunDetail}, {@link RunReporting} and how a run and the port carry them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleRunDetailTest {

    /** The count of rows queued. */
    private static final String QUEUED = "queued";

    /** The count of rows skipped. */
    private static final String SKIPPED = "skipped";

    /** The count of rows deleted. */
    private static final String DELETED = "deleted";

    /** An application sentence key. */
    private static final String OWN_KEY = "sample.tags.all-tagged";

    /** A count of three. */
    private static final long THREE = 3L;

    /** A count of nine. */
    private static final long NINE = 9L;

    /** A count of four. */
    private static final long FOUR = 4L;

    /** A count of seven. */
    private static final long SEVEN = 7L;

    /** Rows a purge deleted. */
    private static final long PURGED = 25L;

    /** Batches a purge issued. */
    private static final int PURGE_BATCHES = 2;

    /** The schedule name of the fixtures. */
    private static final String NAME = "track-tags";

    /** The moment the fixtures start at. */
    private static final Instant STARTED_AT = Instant.parse("2026-01-01T02:00:00Z");

    private static ScheduleRunDetail completed(final long queued) {

        return ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, Map.of(QUEUED, queued));
    }

    @Test
    void shouldNameTheFrameworkSentenceAfterTheReason() {

        assertThat(ScheduleRunDetail.Reason.NOTHING_PENDING.messageKey())
            .isEqualTo("ultima-nexus.schedule.run.nothing-pending");
        assertThat(ScheduleRunDetail.of(ScheduleRunDetail.Reason.QUOTA_EXHAUSTED, Map.of()).messageKey())
            .isEqualTo("ultima-nexus.schedule.run.quota-exhausted");
    }

    @Test
    void shouldKeepAnApplicationSentenceWhenGiven() {

        final ScheduleRunDetail detail
            = ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, OWN_KEY, Map.of());

        assertThat(detail.messageKey()).isEqualTo(OWN_KEY);
    }

    @Test
    void shouldSortAndFreezeTheCounts() {

        final Map<String, Long> given = new HashMap<>();

        given.put(SKIPPED, THREE);
        given.put(QUEUED, 1L);

        final ScheduleRunDetail detail = ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, given);

        given.put("later", NINE);
        assertThat(detail.counts()).containsExactly(Map.entry(QUEUED, 1L), Map.entry(SKIPPED, THREE));
        assertThatThrownBy(() -> detail.counts().put("x", 1L)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectNegativeCount() {

        assertThatThrownBy(() -> completed(-1)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not be negative");
    }

    @Test
    void shouldRejectMalformedCountNameOrKey() {

        assertThatThrownBy(() -> ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, Map.of("Bad Name", 1L)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("count name");
        assertThatThrownBy(() -> ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, "Bad Key", Map.of()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("message key");
    }

    @Test
    void shouldRejectMoreCountsThanTheBound() {

        final Map<String, Long> many = new HashMap<>();

        for (int index = 0; index <= ScheduleRunDetail.MAX_COUNTS; index++) {

            many.put("count" + index, 1L);
        }
        assertThatThrownBy(() -> ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, many))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("at most");
    }

    @Test
    void shouldAddTheCountsOfMergedParts() {

        final ScheduleRunDetail merged = completed(2).merge(completed(THREE + 2));

        assertThat(merged.counts()).containsEntry(QUEUED, SEVEN);
        assertThat(merged.reason()).isEqualTo(ScheduleRunDetail.Reason.COMPLETED);
    }

    @Test
    void shouldShowTheReasonThatMattersMostWhenPartsDiffer() {

        final ScheduleRunDetail nothing = ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, Map.of());
        final ScheduleRunDetail paused = ScheduleRunDetail.of(ScheduleRunDetail.Reason.PAUSED, Map.of());

        assertThat(nothing.merge(completed(1)).reason()).isEqualTo(ScheduleRunDetail.Reason.COMPLETED);
        assertThat(completed(1).merge(nothing).reason()).isEqualTo(ScheduleRunDetail.Reason.COMPLETED);
        assertThat(completed(1).merge(paused).reason()).isEqualTo(ScheduleRunDetail.Reason.PAUSED);
        assertThat(paused.merge(completed(1)).messageKey()).isEqualTo(paused.messageKey());
        assertThat(paused.merge(completed(1)).counts()).containsEntry(QUEUED, 1L);
    }

    @Test
    void shouldKeepTheEarliestResumeMoment() {

        final Instant early = STARTED_AT;
        final Instant late = STARTED_AT.plusSeconds(60);
        final ScheduleRunDetail first = ScheduleRunDetail.quotaExhausted(Map.of(), late);
        final ScheduleRunDetail second = ScheduleRunDetail.quotaExhausted(Map.of(), early);

        assertThat(first.merge(second).resumeAt()).isEqualTo(early);
        assertThat(second.merge(first).resumeAt()).isEqualTo(early);
        assertThat(first.merge(completed(1)).resumeAt()).isEqualTo(late);
        assertThat(completed(1).merge(first).resumeAt()).isEqualTo(late);
    }

    @Test
    void shouldCarryTheDetailOnlyWhenGiven() {

        final ScheduleRun plain = ScheduleRun.succeeded(NAME, STARTED_AT, Duration.ofMillis(10));
        final ScheduleRun reported = plain.withDetail(completed(FOUR));

        assertThat(plain.detail()).isNull();
        assertThat(reported.detail()).isEqualTo(completed(FOUR));
        assertThat(reported.outcome()).isEqualTo(plain.outcome());
        assertThat(reported.startedAt()).isEqualTo(plain.startedAt());
    }

    @Test
    void shouldReportPurgeAsNothingPendingCompletedOrPartial() {

        assertThat(new ExpiryResult(0, 1, false).runDetail().reason())
            .isEqualTo(ScheduleRunDetail.Reason.NOTHING_PENDING);
        assertThat(new ExpiryResult(0, 1, false).runDetail().counts()).containsEntry(DELETED, 0L);
        assertThat(new ExpiryResult(PURGED, PURGE_BATCHES, false).runDetail().reason())
            .isEqualTo(ScheduleRunDetail.Reason.COMPLETED);
        assertThat(new ExpiryResult(PURGED, PURGE_BATCHES, false).runDetail().counts()).containsEntry(DELETED, PURGED)
            .containsEntry("batches", (long) PURGE_BATCHES);
        assertThat(new ExpiryResult(PURGED * FOUR, PURGE_BATCHES, true).runDetail().reason())
            .isEqualTo(ScheduleRunDetail.Reason.PARTIAL);
    }

    @Test
    void shouldRunReportingTaskThroughBlockingRegistrationByDefault() {

        final AtomicReference<Runnable> registered = new AtomicReference<>();
        final AtomicReference<RunReporting> produced = new AtomicReference<>();
        final ScheduledTaskPort port = new BlockingOnlyPort(registered);

        port.registerReporting(ScheduleDefinition.fixedDelay(NAME, Duration.ofMinutes(1), Duration.ZERO), () -> {

            produced.set(completed(1));
            return produced.get();
        });
        registered.get().run();

        assertThat(produced.get()).isNotNull();
    }
}
