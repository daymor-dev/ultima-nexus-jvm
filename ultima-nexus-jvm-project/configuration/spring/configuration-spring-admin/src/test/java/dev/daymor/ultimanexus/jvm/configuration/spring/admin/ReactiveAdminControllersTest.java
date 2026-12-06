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

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStatsPort;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelQuota;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class ReactiveAdminControllersTest {

    /** The running jobs the fake store reports. */
    private static final long RUNNING_JOBS = 4L;

    /** The settings with every group open. */
    private static final AdminProperties PROPERTIES = AdminFixtures.OPEN;

    /** A fixture of the test. */
    private final FakeSchedules schedules = new FakeSchedules();

    /** The controller under test. */
    private final ReactiveScheduleAdminController controller
        = new ReactiveScheduleAdminController(new ScheduleAdmin(schedules, PROPERTIES), PROPERTIES);

    private static <T> Mono<T> as(final String authority, final Mono<T> call) {

        return call.contextWrite(ReactiveSecurityContextHolder
            .withAuthentication(new TestingAuthenticationToken("someone", "secret", authority)));
    }

    @Test
    void shouldAnswerUnauthorizedWhenNobodyIsSignedIn() {

        StepVerifier.create(controller.schedules())
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED))
            .verifyComplete();
    }

    @Test
    void shouldAnswerForbiddenWhenTheCallerLacksTheRoleAndNotRunTheSchedule() {

        StepVerifier.create(as(AdminFixtures.USER_AUTHORITY, controller.run(FakeSchedules.NAME)))
            .assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(response.getBody()).isEqualTo(AdminError.forbidden());
            })
            .verifyComplete();
        assertThat(schedules.started()).isZero();
    }

    @Test
    void shouldAnswerForbiddenBeforeLookingUpTheScheduleWhenCallerLacksTheRole() {

        StepVerifier.create(as(AdminFixtures.USER_AUTHORITY, controller.run(AdminFixtures.UNKNOWN)))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
        StepVerifier.create(as(AdminFixtures.USER_AUTHORITY, controller.run("a b")))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
    }

    @Test
    void shouldListTheSchedulesWhenTheCallerHoldsTheRole() {

        StepVerifier.create(as(AdminFixtures.OPERATOR_AUTHORITY, controller.schedules())).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat((List<?>) response.getBody()).hasSize(1);
        }).verifyComplete();
    }

    @Test
    void shouldReturnTheRunWithOkAndAnswerConflictToSecondCallWhileItGoes() {

        final CompletableFuture<ResponseEntity<Object>> first
            = as(AdminFixtures.OPERATOR_AUTHORITY, controller.run(FakeSchedules.NAME)).toFuture();

        StepVerifier.create(as(AdminFixtures.OPERATOR_AUTHORITY, controller.run(FakeSchedules.NAME)))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT))
            .verifyComplete();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));

        assertThat(first.join().getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(schedules.started()).isEqualTo(1);
    }

    @Test
    void shouldReturnTheDetailOfTheRunWhenTheTaskReportsIt() {

        final CompletableFuture<ResponseEntity<Object>> run
            = as(AdminFixtures.OPERATOR_AUTHORITY, controller.run(FakeSchedules.NAME)).toFuture();

        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED).withDetail(AdminFixtures.NOTHING_PENDING));

        assertThat(run.join().getBody()).isInstanceOfSatisfying(RunView.class,
            view -> assertThat(view.detail()).isEqualTo(AdminFixtures.NOTHING_PENDING_VIEW));
    }

    @Test
    void shouldShowTheQuotaStatusAndRefuseAnOutsider() {

        final AiQuotaGovernor governor = mock(AiQuotaGovernor.class);
        final QuotaStatus status
            = QuotaStatus.of(List.of(new ModelQuota("m", 3, 497, 500, FakeSchedules.STARTED_AT, null)),
                new ModelQuota("e", 0, 100, 100, FakeSchedules.STARTED_AT, null), FakeSchedules.STARTED_AT);
        given(governor.status()).willReturn(Mono.just(status));
        final ReactiveQuotaAdminController quota = new ReactiveQuotaAdminController(governor, PROPERTIES);

        StepVerifier.create(as(AdminFixtures.OPERATOR_AUTHORITY, quota.quota()))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(status))
            .verifyComplete();
        StepVerifier.create(as(AdminFixtures.USER_AUTHORITY, quota.quota()))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
    }

    @Test
    void shouldAnswerServiceUnavailableWhenTheQuotaCannotBeRead() {

        final AiQuotaGovernor governor = mock(AiQuotaGovernor.class);
        given(governor.status()).willReturn(Mono.error(new IllegalStateException("secret-host")));

        StepVerifier
            .create(
                as(AdminFixtures.OPERATOR_AUTHORITY, new ReactiveQuotaAdminController(governor, PROPERTIES).quota()))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(AdminError.quotaUnavailable()))
            .verifyComplete();
    }

    private static Flow.Publisher<Map<JobState, Long>> counts(final Map<JobState, Long> counts) {

        return JdkFlowAdapter.publisherToFlowPublisher(Mono.just(counts));
    }

    @Test
    void shouldShowTheJobCountsAndRefuseAnOutsider() {

        final ReactiveJobStatsPort stats = () -> counts(Map.of(JobState.RUNNING, RUNNING_JOBS));
        final ReactiveJobAdminController jobs = new ReactiveJobAdminController(stats, PROPERTIES);

        StepVerifier.create(as(AdminFixtures.OPERATOR_AUTHORITY, jobs.jobs())).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(new JobCounts(
                Map.of("PENDING", 0L, "RUNNING", RUNNING_JOBS, "SUCCEEDED", 0L, "FAILED", 0L, "CANCELLED", 0L)));
        }).verifyComplete();
        StepVerifier.create(jobs.jobs())
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED))
            .verifyComplete();
    }

    @Test
    void shouldAnswerServiceUnavailableWhenTheJobStoreFails() {

        final ReactiveJobStatsPort broken = () -> JdkFlowAdapter
            .publisherToFlowPublisher(Mono.<Map<JobState, Long>>error(new IllegalStateException("x")));

        StepVerifier
            .create(as(AdminFixtures.OPERATOR_AUTHORITY, new ReactiveJobAdminController(broken, PROPERTIES).jobs()))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(AdminError.jobsUnavailable()))
            .verifyComplete();
    }

    @Test
    void shouldStartAtOnceFollowTheRunAndRefuseAnOutsider() {

        final ScheduleAdmin admin = new ScheduleAdmin(schedules, PROPERTIES);
        final ReactiveScheduleAdminController started = new ReactiveScheduleAdminController(admin, PROPERTIES);

        final ResponseEntity<Object> accepted
            = as(AdminFixtures.OPERATOR_AUTHORITY, started.start(FakeSchedules.NAME)).block();
        final String id = ((RunStartedView) accepted.getBody()).run().id();

        assertThat(accepted.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(as(AdminFixtures.USER_AUTHORITY, started.start(FakeSchedules.NAME)).block().getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(as(AdminFixtures.USER_AUTHORITY, started.progress(FakeSchedules.NAME, id)).block().getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(as(AdminFixtures.OPERATOR_AUTHORITY, started.progress(FakeSchedules.NAME, id)).block().getBody())
            .isInstanceOfSatisfying(RunReport.class, report -> assertThat(report.state()).isEqualTo(RunState.RUNNING));
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));
        assertThat(as(AdminFixtures.OPERATOR_AUTHORITY, started.progress(FakeSchedules.NAME, id)).block().getBody())
            .isInstanceOfSatisfying(RunReport.class, report -> assertThat(report.state()).isEqualTo(RunState.DONE));
        assertThat(as(AdminFixtures.OPERATOR_AUTHORITY, started.progress(FakeSchedules.NAME, "garbage")).block()
            .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
