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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStatsPort;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelQuota;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class AdminControllersTest {

    /** The settings with every group open. */
    private static final AdminProperties PROPERTIES = AdminFixtures.OPEN;

    /** A fixture of the test. */
    private final FakeSchedules schedules = new FakeSchedules();

    /** The controller under test. */
    private final ScheduleAdminController scheduleController
        = new ScheduleAdminController(new ScheduleAdmin(schedules, PROPERTIES), PROPERTIES);

    @AfterEach
    void clearTheCaller() {

        SecurityContextHolder.clearContext();
    }

    private static void signInWith(final String authority) {

        final Authentication caller = new TestingAuthenticationToken("someone", "secret", authority);
        SecurityContextHolder.setContext(new SecurityContextImpl(caller));
    }

    @Test
    void shouldAnswerUnauthorizedWithTypedBodyWhenNobodyIsSignedIn() {

        final ResponseEntity<Object> response = scheduleController.schedules();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isEqualTo(AdminError.unauthenticated());
    }

    @Test
    void shouldAnswerForbiddenWhenTheCallerLacksTheRole() {

        signInWith(AdminFixtures.USER_AUTHORITY);

        final ResponseEntity<Object> response = scheduleController.schedules();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(AdminError.forbidden());
    }

    @Test
    void shouldNotRunTheScheduleWhenTheCallerLacksTheRole() {

        signInWith(AdminFixtures.USER_AUTHORITY);

        final ResponseEntity<Object> response = scheduleController.run(FakeSchedules.NAME).toCompletableFuture().join();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(schedules.started()).isZero();
    }

    @Test
    void shouldListTheSchedulesWhenTheCallerHoldsTheRole() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);

        final ResponseEntity<Object> response = scheduleController.schedules();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).hasSize(1);
    }

    @Test
    void shouldReturnTheRunWithOkWhenTheScheduleFinishes() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        final CompletableFuture<ResponseEntity<Object>> response
            = scheduleController.run(FakeSchedules.NAME).toCompletableFuture();
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));

        assertThat(response.join().getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.join().getBody()).isInstanceOfSatisfying(RunView.class, view -> {

            assertThat(view.outcome()).isEqualTo(AdminFixtures.SUCCEEDED);
            assertThat(view.startedAt()).isEqualTo(AdminFixtures.STARTED_TEXT);
            assertThat(view.run().kind()).isEqualTo(RunHandle.SCHEDULE);
            assertThat(view.run().name()).isEqualTo(FakeSchedules.NAME);
        });
    }

    @Test
    void shouldAnswerConflictWhenTheScheduleIsRunning() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        scheduleController.run(FakeSchedules.NAME);

        final ResponseEntity<Object> second = scheduleController.run(FakeSchedules.NAME).toCompletableFuture().join();

        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(second.getBody()).isEqualTo(AdminError.scheduleRunning());
    }

    @Test
    void shouldAnswerForbiddenBeforeLookingUpTheScheduleWhenCallerLacksTheRole() {

        signInWith(AdminFixtures.USER_AUTHORITY);

        assertThat(scheduleController.run(AdminFixtures.UNKNOWN).toCompletableFuture().join().getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(scheduleController.run("a b").toCompletableFuture().join().getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldAnswerNotFoundAndBadRequestForUnknownAndMalformedNames() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);

        assertThat(scheduleController.run(AdminFixtures.UNKNOWN).toCompletableFuture().join().getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(scheduleController.run("a b").toCompletableFuture().join().getStatusCode())
            .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldAnswerInternalServerErrorWithFixedBodyWhenTheRunBreaks() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        final CompletableFuture<ResponseEntity<Object>> response
            = scheduleController.run(FakeSchedules.NAME).toCompletableFuture();
        schedules.failNext(new IllegalStateException("jdbc:postgresql://secret-host/db"));

        assertThat(response.join().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.join().getBody()).isEqualTo(AdminError.runFailed());
    }

    @Test
    void shouldAnswerAcceptedWhenTheRunOutlastsTheWait() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        final AdminProperties impatient
            = new AdminProperties("/admin", new AdminProperties.Group("OPERATOR"), new AdminProperties.Group(null),
                new AdminProperties.Group(null), java.time.Duration.ofMillis(50), false, AdminFixtures.RETENTION);
        final ScheduleAdminController controller
            = new ScheduleAdminController(new ScheduleAdmin(schedules, impatient), impatient);

        final ResponseEntity<Object> response = controller.run(FakeSchedules.NAME).toCompletableFuture().join();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isInstanceOfSatisfying(RunInProgressView.class, view -> {

            assertThat(view.code()).isEqualTo(AdminError.runInProgress().code());
            assertThat(view.run().kind()).isEqualTo(RunHandle.SCHEDULE);
        });
    }

    @Test
    void shouldShowTheQuotaStatusToTheOperator() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        final AiQuotaGovernor governor = mock(AiQuotaGovernor.class);
        final QuotaStatus status
            = QuotaStatus.of(List.of(new ModelQuota("m", 3, 497, 500, FakeSchedules.STARTED_AT, null)),
                new ModelQuota("e", 0, 100, 100, FakeSchedules.STARTED_AT, null), FakeSchedules.STARTED_AT);
        given(governor.status()).willReturn(Mono.just(status));

        final ResponseEntity<Object> response
            = new QuotaAdminController(governor, PROPERTIES).quota().toCompletableFuture().join();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(status);
    }

    @Test
    void shouldRefuseTheQuotaStatusToCallerWithoutTheRole() {

        signInWith(AdminFixtures.USER_AUTHORITY);
        final AiQuotaGovernor governor = mock(AiQuotaGovernor.class);

        final ResponseEntity<Object> response
            = new QuotaAdminController(governor, PROPERTIES).quota().toCompletableFuture().join();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldAnswerServiceUnavailableWithFixedBodyWhenTheQuotaCannotBeRead() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        final AiQuotaGovernor governor = mock(AiQuotaGovernor.class);
        given(governor.status()).willReturn(Mono.error(new IllegalStateException("r2dbc://secret-host")));

        final ResponseEntity<Object> response
            = new QuotaAdminController(governor, PROPERTIES).quota().toCompletableFuture().join();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isEqualTo(AdminError.quotaUnavailable());
    }

    @Test
    void shouldShowEveryJobStateWithZeroForTheEmptyOnes() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        final JobStatsPort stats = () -> Map.of(JobState.PENDING, 2L, JobState.FAILED, 1L);

        final ResponseEntity<Object> response = new JobAdminController(stats, PROPERTIES).jobs();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(
            new JobCounts(Map.of("PENDING", 2L, "RUNNING", 0L, "SUCCEEDED", 0L, "FAILED", 1L, "CANCELLED", 0L)));
    }

    @Test
    void shouldRefuseTheJobCountsToCallerWithoutTheRole() {

        signInWith(AdminFixtures.USER_AUTHORITY);

        final ResponseEntity<Object> response = new JobAdminController(Map::of, PROPERTIES).jobs();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldAnswerServiceUnavailableWithFixedBodyWhenTheJobStoreFails() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        final JobStatsPort broken = () -> {

            throw new IllegalStateException("connection to secret-host refused");
        };

        final ResponseEntity<Object> response = new JobAdminController(broken, PROPERTIES).jobs();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isEqualTo(AdminError.jobsUnavailable());
    }
}
