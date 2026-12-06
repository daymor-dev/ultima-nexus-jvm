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

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleAdminTest {

    /** A fixture of the test. */
    private final FakeSchedules schedules = new FakeSchedules();

    private static AdminProperties properties(final Duration wait, final boolean exposeFailures) {

        final AdminProperties.Group closed = new AdminProperties.Group(null);

        return new AdminProperties("/admin", new AdminProperties.Group("OPERATOR"), closed, closed, wait,
            exposeFailures, AdminFixtures.RETENTION);
    }

    private ScheduleAdmin admin() {

        return new ScheduleAdmin(schedules, properties(AdminFixtures.WAIT, false));
    }

    @Test
    void shouldListTheScheduleWithoutLastRunWhenItHasNotFired() {

        assertThat(admin().list()).singleElement().satisfies(view -> {

            assertThat(view.name()).isEqualTo(FakeSchedules.NAME);
            assertThat(view.kind()).isEqualTo("CRON");
            assertThat(view.enabled()).isTrue();
            assertThat(view.runNowInProgress()).isFalse();
            assertThat(view.cadence()).isEqualTo("0 0 2 * * *");
            assertThat(view.nextRunAt()).isEqualTo("2026-11-01T02:00:00Z");
            assertThat(view.lastRun()).isNull();
        });
    }

    @Test
    void shouldListTheScheduleAsInProgressWhileRunNowGoesAndNotAfter() {

        final ScheduleAdmin admin = admin();
        admin.run(FakeSchedules.NAME);

        assertThat(admin.list().getFirst().runNowInProgress()).isTrue();

        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));

        assertThat(admin.list().getFirst().runNowInProgress()).isFalse();
    }

    @Test
    void shouldListTheLastRunWithoutItsFailureMessageByDefault() {

        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.FAILED));

        assertThat(admin().list().getFirst().lastRun()).isEqualTo(
            new RunView("FAILED", AdminFixtures.STARTED_TEXT, AdminFixtures.RUN_MILLIS, null, null, null, null));
    }

    @Test
    void shouldListDetailOfLastRunAndNoneForRunThatReportsNothing() {

        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));

        assertThat(admin().list().getFirst().lastRun().detail()).isNull();

        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.SUCCEEDED).withDetail(AdminFixtures.NOTHING_PENDING));

        assertThat(admin().list().getFirst().lastRun().detail()).isEqualTo(AdminFixtures.NOTHING_PENDING_VIEW);
    }

    @Test
    void shouldReturnTheDetailOfTheRunSoNothingToDoIsSaid() {

        final CompletableFuture<RunResult> result = admin().run(FakeSchedules.NAME).toCompletableFuture();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED).withDetail(AdminFixtures.NOTHING_PENDING));

        assertThat(result.join().run().detail()).isEqualTo(AdminFixtures.NOTHING_PENDING_VIEW);
    }

    @Test
    void shouldShowWhenQuotaOpensAgainInTheDetail() {

        final Instant resumeAt = Instant.parse("2026-11-02T00:00:00Z");

        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.SUCCEEDED)
            .withDetail(ScheduleRunDetail.quotaExhausted(AdminFixtures.NONE_QUEUED, resumeAt)));

        assertThat(admin().list().getFirst().lastRun().detail()).isEqualTo(new RunDetailView("QUOTA_EXHAUSTED",
            "ultima-nexus.schedule.run.quota-exhausted", AdminFixtures.NONE_QUEUED, resumeAt.toString()));
    }

    @Test
    void shouldListTheFailureMessageWhenTheOperatorAllowsIt() {

        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.FAILED));
        final ScheduleAdmin exposing = new ScheduleAdmin(schedules, properties(AdminFixtures.WAIT, true));

        assertThat(exposing.list().getFirst().lastRun().failure()).contains("password authentication failed");
    }

    @Test
    void shouldRefuseNameOutsideThePatternWithoutLookingItUp() {

        final RunResult result = admin().run("../etc/passwd").toCompletableFuture().join();

        assertThat(result.status()).isEqualTo(RunResult.Status.INVALID_NAME);
        assertThat(schedules.started()).isZero();
    }

    @Test
    void shouldAnswerNotFoundWhenNoScheduleHasTheName() {

        assertThat(admin().run("unknown").toCompletableFuture().join().status()).isEqualTo(RunResult.Status.NOT_FOUND);
    }

    @Test
    void shouldReturnTheRunWhenTheScheduleFinishes() {

        final CompletableFuture<RunResult> result = admin().run(FakeSchedules.NAME).toCompletableFuture();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));

        final RunResult finished = result.join();

        assertThat(finished.status()).isEqualTo(RunResult.Status.COMPLETED);
        assertThat(finished.run().outcome()).isEqualTo(AdminFixtures.SUCCEEDED);
        assertThat(finished.run().run()).isEqualTo(finished.ref());
        assertThat(finished.ref().kind()).isEqualTo("SCHEDULE");
    }

    @Test
    void shouldAnswerRunningWhenSecondRunIsAskedWhileTheFirstGoes() {

        final ScheduleAdmin admin = admin();
        final CompletableFuture<RunResult> first = admin.run(FakeSchedules.NAME).toCompletableFuture();

        final RunResult second = admin.run(FakeSchedules.NAME).toCompletableFuture().join();

        assertThat(second.status()).isEqualTo(RunResult.Status.RUNNING);
        assertThat(schedules.started()).isEqualTo(1);
        assertThat(first).isNotDone();
    }

    @Test
    void shouldAllowRunAgainWhenTheFirstHasEnded() {

        final ScheduleAdmin admin = admin();
        admin.run(FakeSchedules.NAME);
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));

        final CompletableFuture<RunResult> again = admin.run(FakeSchedules.NAME).toCompletableFuture();

        assertThat(again).isNotDone();
        assertThat(schedules.started()).isEqualTo(2);
    }

    @Test
    void shouldAnswerRunningWhenTheScheduleSkippedBecauseItsOwnCadenceIsRunning() {

        final CompletableFuture<RunResult> result = admin().run(FakeSchedules.NAME).toCompletableFuture();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SKIPPED));

        assertThat(result.join().status()).isEqualTo(RunResult.Status.RUNNING);
    }

    @Test
    void shouldAnswerNotOwnedWhenAnotherInstanceHoldsTheLock() {

        final CompletableFuture<RunResult> result = admin().run(FakeSchedules.NAME).toCompletableFuture();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.NOT_OWNED));

        assertThat(result.join().status()).isEqualTo(RunResult.Status.NOT_OWNED);
    }

    @Test
    void shouldAnswerTimedOutAndKeepTheGuardWhenTheRunOutlastsTheWait() {

        final ScheduleAdmin impatient = new ScheduleAdmin(schedules, properties(Duration.ofMillis(50), false));

        final RunResult first = impatient.run(FakeSchedules.NAME).toCompletableFuture().join();
        final RunResult second = impatient.run(FakeSchedules.NAME).toCompletableFuture().join();

        assertThat(first.status()).isEqualTo(RunResult.Status.TIMED_OUT);
        assertThat(second.status()).isEqualTo(RunResult.Status.RUNNING);
    }

    @Test
    void shouldAnswerErrorAndReleaseTheGuardWhenTheRunFailsAbnormally() {

        final ScheduleAdmin admin = admin();
        final CompletableFuture<RunResult> result = admin.run(FakeSchedules.NAME).toCompletableFuture();
        schedules.failNext(new IllegalStateException("boom"));

        assertThat(result.join().status()).isEqualTo(RunResult.Status.ERROR);
        assertThat(admin.run(FakeSchedules.NAME).toCompletableFuture()).isNotDone();
    }

    @Test
    void shouldAnswerErrorAndReleaseTheGuardWhenTheRunCannotBeStarted() {

        final ScheduleAdmin admin = admin();
        schedules.failToStartWith(new IllegalStateException("scheduler stopped"));

        assertThat(admin.run(FakeSchedules.NAME).toCompletableFuture().join().status())
            .isEqualTo(RunResult.Status.ERROR);

        schedules.failToStartWith(null);
        assertThat(admin.run(FakeSchedules.NAME).toCompletableFuture()).isNotDone();
    }
}
