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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for what a run reports it did, on the blocking and the publisher form of
 * {@link SpringScheduledTaskAdapter}, run against a real scheduler.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleRunDetailReportingTest {

    /** The schedule name used across the fixtures. */
    private static final String NAME = "ai-enrichment-sweep:track-tags";

    /** A cadence far enough away that only an explicit firing runs the task. */
    private static final ScheduleDefinition HOURLY
        = ScheduleDefinition.fixedDelay(NAME, Duration.ofHours(1), Duration.ofHours(1));

    /** How long a test waits for something that must happen. */
    private static final long WAIT_SECONDS = 5;

    /** The count of rows queued. */
    private static final String QUEUED_COUNT = "queued";

    /** Rows the first part of a publisher run queued. */
    private static final long FIRST_ROWS = 2;

    /** Rows the second part of a publisher run queued. */
    private static final long SECOND_ROWS = 3;

    /** The scheduler the adapter submits to. */
    private ThreadPoolTaskScheduler scheduler;

    @BeforeEach
    void setUp() {

        scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.initialize();
    }

    @AfterEach
    void tearDown() {

        scheduler.shutdown();
    }

    private SpringScheduledTaskAdapter adapter() {

        return new SpringScheduledTaskAdapter(scheduler, Clock.systemUTC());
    }

    private static ScheduleRunDetail queued(final long rows) {

        return ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, Map.of(QUEUED_COUNT, rows));
    }

    @Test
    void shouldKeepWhatBlockingTaskReportedWithRun() {

        final SpringScheduledTaskAdapter adapter = adapter();
        final ScheduleRunDetail nothing = ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, Map.of());

        adapter.registerReporting(HOURLY, () -> nothing);

        final ScheduleRun run = adapter.runNow(NAME).orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(run.detail()).isEqualTo(nothing);
        assertThat(adapter.lastRun(NAME).orElseThrow().detail()).isEqualTo(nothing);
    }

    @Test
    void shouldRecordNoDetailWhenBlockingTaskReportsNothing() {

        final SpringScheduledTaskAdapter adapter = adapter();

        adapter.registerReporting(HOURLY, () -> null);

        assertThat(adapter.runNow(NAME).orElseThrow().detail()).isNull();
    }

    @Test
    void shouldRecordNoDetailForPlainRunnable() {

        final SpringScheduledTaskAdapter adapter = adapter();
        final AtomicInteger ran = new AtomicInteger();

        adapter.register(HOURLY, ran::incrementAndGet);

        assertThat(adapter.runNow(NAME).orElseThrow().detail()).isNull();
        assertThat(ran).hasValue(1);
    }

    @Test
    void shouldRecordNoDetailForFailedReportingTask() {

        final SpringScheduledTaskAdapter adapter = adapter();

        adapter.registerReporting(HOURLY, () -> {

            throw new IllegalStateException("store unreachable");
        });

        final ScheduleRun run = adapter.runNow(NAME).orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.FAILED);
        assertThat(run.detail()).isNull();
    }

    @Test
    void shouldMergeDetailsPublisherEmitsAndIgnoreOtherValues() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final SpringScheduledTaskAdapter adapter = adapter();

        adapter.registerReactive(HOURLY, () -> publisher);

        final CompletableFuture<Optional<ScheduleRun>> pending = adapter.runNowAsync(NAME).toCompletableFuture();

        publisher.awaitSubscribed();
        publisher.emit(queued(FIRST_ROWS));
        publisher.emit("not a report");
        publisher.emit(queued(SECOND_ROWS));
        publisher.complete();

        final ScheduleRun run = pending.get(WAIT_SECONDS, TimeUnit.SECONDS).orElseThrow();

        assertThat(run.detail()).isNotNull();
        assertThat(run.detail().counts()).containsEntry(QUEUED_COUNT, FIRST_ROWS + SECOND_ROWS);
        assertThat(adapter.lastRun(NAME).orElseThrow().detail()).isEqualTo(run.detail());
    }

    @Test
    void shouldRecordNoDetailWhenPublisherEmitsNothingReporting() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final SpringScheduledTaskAdapter adapter = adapter();

        adapter.registerReactive(HOURLY, () -> publisher);

        final CompletableFuture<Optional<ScheduleRun>> pending = adapter.runNowAsync(NAME).toCompletableFuture();

        publisher.awaitSubscribed();
        publisher.emit("a value");
        publisher.complete();

        assertThat(pending.get(WAIT_SECONDS, TimeUnit.SECONDS).orElseThrow().detail()).isNull();
    }
}
