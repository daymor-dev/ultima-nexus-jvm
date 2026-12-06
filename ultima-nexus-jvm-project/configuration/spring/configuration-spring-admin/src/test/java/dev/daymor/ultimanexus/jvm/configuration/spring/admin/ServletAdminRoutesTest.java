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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelQuota;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Drives the blocking controllers through Spring MVC itself: the mapping with its placeholder, the
 * {@code CompletionStage} return that releases the request thread, and the JSON bodies. It uses the AssertJ-based
 * {@link MockMvcTester}, so no servlet type appears in the test.
 */
class ServletAdminRoutesTest {

    /** The quota route. */
    private static final String QUOTA = "/admin/quota";

    /** The job route. */
    private static final String JOBS = "/admin/jobs";

    /** The limit of the fake models. */
    private static final int LIMIT = 500;

    /** What the fake model has used. */
    private static final int USED = 3;

    /** The schedule collection. */
    private static final String SCHEDULES = "/admin/schedules";

    /** The run-now route of the fake schedule. */
    private static final String RUN = SCHEDULES + "/" + FakeSchedules.NAME + "/run";

    /** The segment of the follow route. */
    private static final String RUNS_SEGMENT = "/runs/";

    /** The start route's last segment. */
    private static final String RUNS = "/runs";

    /** The start of the run reference in the JSON. */
    private static final String RUN_ID_JSON = "\"run\":{\"id\":\"";

    /** The settings with every group open. */
    private static final AdminProperties PROPERTIES = AdminFixtures.OPEN;

    /** The schedules the routes act on. */
    private final FakeSchedules schedules = new FakeSchedules();

    /** The schedule service the controller uses, kept to hold a run open. */
    private final ScheduleAdmin admin = new ScheduleAdmin(schedules, PROPERTIES);

    /** The Spring MVC under test. */
    private MockMvcTester mvc;

    @BeforeEach
    void setUp() {

        final AiQuotaGovernor governor = mock(AiQuotaGovernor.class);
        given(governor.status()).willReturn(Mono.just(QuotaStatus.of(
            List.of(new ModelQuota("model-a", USED, LIMIT - USED, LIMIT, FakeSchedules.STARTED_AT, null)),
            new ModelQuota("embed", 0, LIMIT, LIMIT, FakeSchedules.STARTED_AT, null), FakeSchedules.STARTED_AT)));
        mvc = MockMvcTester.of(
            List.of(new ScheduleAdminController(admin, PROPERTIES), new QuotaAdminController(governor, PROPERTIES),
                new JobAdminController(() -> Map.of(JobState.PENDING, 2L), PROPERTIES)),
            builder -> builder.addPlaceholderValue("ultima-nexus.admin.path", "/admin").build());
    }

    @AfterEach
    void clearTheCaller() {

        SecurityContextHolder.clearContext();
    }

    private static void signInWith(final String authority) {

        SecurityContextHolder
            .setContext(new SecurityContextImpl(new TestingAuthenticationToken("someone", "secret", authority)));
    }

    @Test
    void shouldAnswerUnauthorizedWithTheTypedBodyWhenNobodyIsSignedIn() {

        assertThat(mvc.get().uri(SCHEDULES).exchange()).hasStatus(HttpStatus.UNAUTHORIZED)
            .bodyText()
            .contains("\"code\":\"unauthenticated\"");
    }

    @Test
    void shouldAnswerForbiddenToEveryRouteWhenCallerLacksTheRole() {

        signInWith(AdminFixtures.USER_AUTHORITY);

        assertThat(mvc.get().uri(SCHEDULES).exchange()).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri(RUN).exchange()).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri(QUOTA).exchange()).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri(JOBS).exchange()).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(schedules.started()).isZero();
    }

    @Test
    void shouldListTheScheduleAsJsonToTheOperator() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);

        assertThat(mvc.get().uri(SCHEDULES).exchange()).hasStatus(HttpStatus.OK)
            .bodyText()
            .contains("\"name\":\"" + FakeSchedules.NAME + "\"")
            .contains("\"kind\":\"CRON\"")
            .contains("\"runNowInProgress\":false");
    }

    @Test
    void shouldRunTheScheduleThroughTheAsyncReturnAndAnswerTheRun() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        schedules.finishAtOnceWith(ScheduleOutcome.SUCCEEDED);

        assertThat(mvc.post().uri(RUN).exchange()).hasStatus(HttpStatus.OK)
            .bodyText()
            .contains("\"outcome\":\"SUCCEEDED\"");
        assertThat(schedules.started()).isEqualTo(1);
    }

    @Test
    void shouldAnswerTheDetailOfTheRunAsJsonWhenTheTaskReportsIt() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        schedules.finishAtOnceWith(ScheduleOutcome.SUCCEEDED);
        schedules.finishAtOnceWithDetail(AdminFixtures.NOTHING_PENDING);

        assertThat(mvc.post().uri(RUN).exchange()).hasStatus(HttpStatus.OK)
            .bodyText()
            .contains("\"detail\":{\"reason\":\"NOTHING_PENDING\","
                + "\"messageKey\":\"ultima-nexus.schedule.run.nothing-pending\","
                + "\"counts\":{\"batches\":0,\"queued\":0},\"resumeAt\":null}");
    }

    @Test
    void shouldAnswerNullDetailWhenTheTaskReportsNothing() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        schedules.finishAtOnceWith(ScheduleOutcome.SUCCEEDED);

        assertThat(mvc.post().uri(RUN).exchange()).hasStatus(HttpStatus.OK).bodyText().contains("\"detail\":null");
    }

    @Test
    void shouldListTheDetailWithTheLastRun() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        schedules.recordLastRun(FakeSchedules.run(ScheduleOutcome.SUCCEEDED).withDetail(AdminFixtures.NOTHING_PENDING));

        assertThat(mvc.get().uri(SCHEDULES).exchange()).hasStatus(HttpStatus.OK)
            .bodyText()
            .contains("\"lastRun\":{\"outcome\":\"SUCCEEDED\"")
            .contains("\"reason\":\"NOTHING_PENDING\"")
            .contains("\"counts\":{\"batches\":0,\"queued\":0}");
    }

    @Test
    void shouldAnswerConflictWhenTheScheduleIsAlreadyRunning() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        admin.run(FakeSchedules.NAME);

        assertThat(mvc.post().uri(RUN).exchange()).hasStatus(HttpStatus.CONFLICT)
            .bodyText()
            .contains("\"code\":\"schedule-running\"");
        assertThat(mvc.get().uri(SCHEDULES).exchange()).bodyText().contains("\"runNowInProgress\":true");
        assertThat(schedules.started()).isEqualTo(1);
    }

    @Test
    void shouldAnswerNotFoundForUnknownSchedule() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);

        assertThat(mvc.post().uri(SCHEDULES + "/unknown/run").exchange()).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldShowTheQuotaStatusAndTheJobCountsAsJson() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);

        assertThat(mvc.get().uri(QUOTA).exchange()).hasStatus(HttpStatus.OK)
            .bodyText()
            .contains("\"model\":\"model-a\"")
            .contains("\"exhausted\":false");
        assertThat(mvc.get().uri(JOBS).exchange()).hasStatus(HttpStatus.OK)
            .bodyText()
            .contains("\"PENDING\":2")
            .contains("\"FAILED\":0");
    }

    @Test
    void shouldStartTheRunAtOnceAndFollowItThroughTheRunsRoute() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);

        final String id = admin.start(FakeSchedules.NAME).ref().id();
        final String follow = SCHEDULES + "/" + FakeSchedules.NAME + RUNS_SEGMENT + id;

        assertThat(mvc.get().uri(follow).exchange()).hasStatus(HttpStatus.OK)
            .bodyText()
            .contains("\"state\":\"RUNNING\"")
            .contains("\"messageKey\":\"ultima-nexus.run.state.running\"")
            .contains(RUN_ID_JSON + id + "\",\"kind\":\"SCHEDULE\"");
        schedules.finishNext(FakeSchedules.run(ScheduleOutcome.SUCCEEDED));
        assertThat(mvc.get().uri(follow).exchange()).hasStatus(HttpStatus.OK).bodyText().contains("\"state\":\"DONE\"");
    }

    @Test
    void shouldAnswerAcceptedWithTheRunToFollowFromTheStartRoute() {

        signInWith(AdminFixtures.OPERATOR_AUTHORITY);

        assertThat(mvc.post().uri(SCHEDULES + "/" + FakeSchedules.NAME + RUNS).exchange())
            .hasStatus(HttpStatus.ACCEPTED)
            .bodyText()
            .contains(RUN_ID_JSON)
            .contains("\"report\":{");
        assertThat(mvc.post().uri(SCHEDULES + "/" + FakeSchedules.NAME + RUNS).exchange())
            .hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void shouldRefuseTheRunsRoutesWithoutTheRoleAndAnswerNotFoundAndBadRequestForOtherRuns() {

        final String id = admin.start(FakeSchedules.NAME).ref().id();
        final String follow = SCHEDULES + "/" + FakeSchedules.NAME + RUNS_SEGMENT;

        signInWith(AdminFixtures.USER_AUTHORITY);
        assertThat(mvc.get().uri(follow + id).exchange()).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri(follow.substring(0, follow.length() - 1)).exchange()).hasStatus(HttpStatus.FORBIDDEN);
        signInWith(AdminFixtures.OPERATOR_AUTHORITY);
        assertThat(mvc.get().uri(follow + "garbage").exchange()).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri(SCHEDULES + "/unknown/runs/" + id).exchange()).hasStatus(HttpStatus.NOT_FOUND);
    }
}
