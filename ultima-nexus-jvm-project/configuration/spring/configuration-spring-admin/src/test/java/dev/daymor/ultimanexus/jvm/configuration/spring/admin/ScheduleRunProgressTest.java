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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starting a schedule's run at once and following it by its identifier.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleRunProgressTest {

    /** A name no schedule has. */
    private static final String UNKNOWN = "unknown";

    /** A name outside the accepted pattern. */
    private static final String MISNAMED = "../x";

    /** Text that is not an identifier. */
    private static final String GARBAGE = "garbage";

    /** The source a follower names. */
    private static final String SOURCE = "track-tags";

    /** Seconds in a day. */
    private static final long DAY = 86_400L;

    /** A fixture of the test. */
    private final FakeSchedules schedules = new FakeSchedules();

    private static AdminProperties properties() {

        final AdminProperties.Group closed = new AdminProperties.Group(null);

        return new AdminProperties("/admin", new AdminProperties.Group("OPERATOR"), closed, closed, AdminFixtures.WAIT,
            false, AdminFixtures.RETENTION);
    }

    private ScheduleAdmin admin() {

        return new ScheduleAdmin(schedules, properties());
    }

    private static RunReport report(final ResponseEntity<Object> response) {

        return (RunReport) response.getBody();
    }

    @Test
    void shouldStartTheRunAtOnceAndAnswerTheRunToFollow() {

        final RunResult started = admin().start(FakeSchedules.NAME);

        assertThat(started.status()).isEqualTo(RunResult.Status.STARTED);
        assertThat(started.started().report().state()).isEqualTo(RunState.RUNNING);
        assertThat(started.started().run()).isEqualTo(started.ref());
        assertThat(schedules.started()).isEqualTo(1);
    }

    @Test
    void shouldAnswerRunningToSecondStartWhileTheFirstGoes() {

        final ScheduleAdmin admin = admin();
        admin.start(FakeSchedules.NAME);

        assertThat(admin.start(FakeSchedules.NAME).status()).isEqualTo(RunResult.Status.RUNNING);
        assertThat(schedules.started()).isEqualTo(1);
    }

    @Test
    void shouldRefuseToStartUnknownOrMisnamedSchedule() {

        assertThat(admin().start(UNKNOWN).status()).isEqualTo(RunResult.Status.NOT_FOUND);
        assertThat(admin().start(MISNAMED).status()).isEqualTo(RunResult.Status.INVALID_NAME);
        assertThat(schedules.started()).isZero();
    }

    @Test
    void shouldFollowTheStartedRunFromRunningToDone() {

        final ScheduleAdmin admin = admin();
        final String id = admin.start(FakeSchedules.NAME).ref().id();

        assertThat(report(admin.progress(FakeSchedules.NAME, id)).state()).isEqualTo(RunState.RUNNING);
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));
        final RunReport done = report(admin.progress(FakeSchedules.NAME, id));

        assertThat(done.state()).isEqualTo(RunState.DONE);
        assertThat(done.timing().finishedAt()).isNotNull();
        assertThat(done.run().id()).isEqualTo(id);
    }

    @Test
    void shouldFollowRunThatFoundNothingToDoAsNotNeededWithItsDetail() {

        final ScheduleAdmin admin = admin();
        final String id = admin.start(FakeSchedules.NAME).ref().id();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED).withDetail(AdminFixtures.NOTHING_PENDING));

        final RunReport report = report(admin.progress(FakeSchedules.NAME, id));

        assertThat(report.state()).isEqualTo(RunState.NOT_NEEDED);
        assertThat(report.detail()).isEqualTo(AdminFixtures.NOTHING_PENDING);
    }

    @Test
    void shouldFollowFailedRunAndRunThatThrewAsFailed() {

        final ScheduleAdmin admin = admin();
        final String failed = admin.start(FakeSchedules.NAME).ref().id();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.FAILED));
        final String threw = admin.start(FakeSchedules.NAME).ref().id();
        schedules.failNext(new IllegalStateException("boom"));

        assertThat(report(admin.progress(FakeSchedules.NAME, failed)).state()).isEqualTo(RunState.FAILED);
        assertThat(report(admin.progress(FakeSchedules.NAME, threw)).state()).isEqualTo(RunState.FAILED);
    }

    @Test
    void shouldAnswerNotFoundForRunThisInstanceNeverStartedAndBadRequestForGarbage() {

        final ScheduleAdmin admin = admin();
        final String foreign = new RunRoutes(Clock.systemUTC(), AdminFixtures.RETENTION)
            .ref(RunHandle.SCHEDULE, FakeSchedules.NAME, Instant.now(), 0)
            .id();

        assertThat(admin.progress(FakeSchedules.NAME, foreign).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(admin.progress(FakeSchedules.NAME, GARBAGE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(admin.progress(UNKNOWN, foreign).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(admin.progress(MISNAMED, foreign).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldNameTheWorkTheRunQueuedWhenFollowerOwnsTheSchedule() {

        final RunFollower follower
            = (schedule, run) -> Optional.of(new RunHandle(RunHandle.ENRICHMENT, SOURCE, run.startedAt(), 2));
        final ScheduleAdmin admin = new ScheduleAdmin(schedules, properties(),
            new RunRoutes(Clock.systemUTC(), AdminFixtures.RETENTION), List.of(follower));
        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));

        final RunRef follows = admin.list().getFirst().lastRun().follows();

        assertThat(follows.kind()).isEqualTo(RunHandle.ENRICHMENT);
        assertThat(follows.name()).isEqualTo(SOURCE);
        assertThat(admin().list().getFirst().lastRun().follows()).isNull();
    }

    @Test
    void shouldCarryTheQueuedWorkOnTheReportOfTheEndedRunAndNotBefore() {

        final RunFollower follower
            = (schedule, run) -> Optional.of(new RunHandle(RunHandle.ENRICHMENT, SOURCE, run.startedAt(), 2));
        final ScheduleAdmin admin = new ScheduleAdmin(schedules, properties(),
            new RunRoutes(Clock.systemUTC(), AdminFixtures.RETENTION), List.of(follower));
        final String id = admin.start(FakeSchedules.NAME).ref().id();

        assertThat(report(admin.progress(FakeSchedules.NAME, id)).follows()).isNull();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));
        final RunRef follows = report(admin.progress(FakeSchedules.NAME, id)).follows();

        assertThat(follows.kind()).isEqualTo(RunHandle.ENRICHMENT);
        assertThat(follows.name()).isEqualTo(SOURCE);
    }

    @Test
    void shouldLeaveFollowsEmptyWhenNoFollowerNamesWork() {

        final ScheduleAdmin admin = admin();
        final String id = admin.start(FakeSchedules.NAME).ref().id();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));

        assertThat(report(admin.progress(FakeSchedules.NAME, id)).follows()).isNull();
    }

    @Test
    void shouldListTheFinishedRunAsLastRunWithTheSameRunRefAndDetailEvenWhenThePortRecordsItLater() {

        final ScheduleAdmin admin = admin();
        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.FAILED, FakeSchedules.STARTED_AT.minusSeconds(DAY)));
        final String id = admin.start(FakeSchedules.NAME).ref().id();

        // The port completes the run before it records it as its own last run: the fake never does.
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED).withDetail(AdminFixtures.NOTHING_PENDING));
        final RunReport done = report(admin.progress(FakeSchedules.NAME, id));

        assertThat(done.state()).isEqualTo(RunState.NOT_NEEDED);
        assertThat(admin.list().getFirst().lastRun()).satisfies(last -> {

            assertThat(last.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED.name());
            assertThat(last.run()).isEqualTo(done.run());
            assertThat(last.detail()).isNotNull();
        });
    }

    @Test
    void shouldKeepAnotherRunThePortRecordedAfterTheFinishedOneAsLastRun() {

        final ScheduleAdmin admin = admin();
        admin.start(FakeSchedules.NAME);
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));
        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.FAILED, FakeSchedules.STARTED_AT.plusSeconds(DAY)));

        assertThat(admin.list().getFirst().lastRun().outcome()).isEqualTo(ScheduleOutcome.FAILED.name());
        assertThat(admin.list().getFirst().lastRun().run()).isNull();
    }
}
