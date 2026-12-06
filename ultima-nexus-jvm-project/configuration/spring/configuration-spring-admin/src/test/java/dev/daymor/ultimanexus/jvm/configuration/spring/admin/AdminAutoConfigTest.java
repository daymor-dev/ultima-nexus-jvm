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

import java.util.Map;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobStatsPort;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStatsPort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AdminAutoConfigTest {

    /** A fixture of the test. */
    private static final String SCHEDULES_ROLE = "ultima-nexus.admin.schedules.role=OPERATOR";

    /** A fixture of the test. */
    private static final String QUOTA_ROLE = "ultima-nexus.admin.ai-quota.role=OPERATOR";

    /** A fixture of the test. */
    private static final String JOBS_ROLE = "ultima-nexus.admin.jobs.role=OPERATOR";

    /** The blocking stack with every capability present. */
    private final WebApplicationContextRunner servlet
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(AdminAutoConfig.class))
            .withBean(ScheduledTaskPort.class, FakeSchedules::new)
            .withBean(AiQuotaGovernor.class, () -> mock(AiQuotaGovernor.class))
            .withBean(JobStatsPort.class, () -> Map::of);

    /** The reactive stack with every capability present. */
    private final ReactiveWebApplicationContextRunner reactive
        = new ReactiveWebApplicationContextRunner().withConfiguration(AutoConfigurations.of(AdminAutoConfig.class))
            .withBean(ScheduledTaskPort.class, FakeSchedules::new)
            .withBean(AiQuotaGovernor.class, () -> mock(AiQuotaGovernor.class))
            .withBean(ReactiveJobStatsPort.class, () -> () -> Flow.Subscriber::onComplete);

    @Test
    void shouldRegisterNoRouteWhenNoRoleIsConfigured() {

        servlet.run(context -> assertThat(context).doesNotHaveBean(ScheduleAdminController.class)
            .doesNotHaveBean(QuotaAdminController.class)
            .doesNotHaveBean(JobAdminController.class));
        reactive.run(context -> assertThat(context).doesNotHaveBean(ReactiveScheduleAdminController.class)
            .doesNotHaveBean(ReactiveQuotaAdminController.class)
            .doesNotHaveBean(ReactiveJobAdminController.class));
    }

    @Test
    void shouldRegisterOnlyTheGroupWhoseRoleIsConfiguredOnTheBlockingStack() {

        servlet.withPropertyValues(SCHEDULES_ROLE)
            .run(context -> assertThat(context).hasSingleBean(ScheduleAdminController.class)
                .hasSingleBean(ScheduleAdmin.class)
                .doesNotHaveBean(QuotaAdminController.class)
                .doesNotHaveBean(JobAdminController.class));
    }

    @Test
    void shouldRegisterEveryGroupOnTheBlockingStackWhenEachHasRole() {

        servlet.withPropertyValues(SCHEDULES_ROLE, QUOTA_ROLE, JOBS_ROLE)
            .run(context -> assertThat(context).hasSingleBean(ScheduleAdminController.class)
                .hasSingleBean(QuotaAdminController.class)
                .hasSingleBean(JobAdminController.class)
                .doesNotHaveBean(ReactiveScheduleAdminController.class));
    }

    @Test
    void shouldRegisterEveryGroupOnTheReactiveStackWhenEachHasRole() {

        reactive.withPropertyValues(SCHEDULES_ROLE, QUOTA_ROLE, JOBS_ROLE)
            .run(context -> assertThat(context).hasSingleBean(ReactiveScheduleAdminController.class)
                .hasSingleBean(ReactiveQuotaAdminController.class)
                .hasSingleBean(ReactiveJobAdminController.class)
                .doesNotHaveBean(ScheduleAdminController.class));
    }

    @Test
    void shouldRegisterNoGroupWhenTheCapabilityItReportsOnIsAbsent() {

        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(AdminAutoConfig.class))
            .withPropertyValues(SCHEDULES_ROLE, QUOTA_ROLE, JOBS_ROLE)
            .run(context -> assertThat(context).doesNotHaveBean(ScheduleAdminController.class)
                .doesNotHaveBean(QuotaAdminController.class)
                .doesNotHaveBean(JobAdminController.class));
    }

    @Test
    void shouldFailTheStartupWhenRoleIsBlankInsteadOfOpeningTheGroup() {

        servlet.withPropertyValues("ultima-nexus.admin.schedules.role= ")
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shouldBindTheConfiguredPathPrefix() {

        servlet.withPropertyValues(SCHEDULES_ROLE, "ultima-nexus.admin.path=/ops")
            .run(context -> assertThat(context.getBean(AdminProperties.class).path()).isEqualTo("/ops"));
    }
}
