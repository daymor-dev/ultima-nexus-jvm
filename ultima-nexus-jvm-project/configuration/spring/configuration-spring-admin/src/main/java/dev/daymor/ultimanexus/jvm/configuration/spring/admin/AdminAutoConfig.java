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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobStatsPort;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStatsPort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;

/**
 * Wires the opt-in operator routes, one group at a time, for the blocking and the reactive stack.
 *
 * <p>
 * A group is wired only when its {@code ultima-nexus.admin.<group>.role} is set and the capability it reports on is
 * present, so nothing is exposed by default and no route answers for a capability the application does not have.
 * The configuration is ordered after the auto-configurations that define the beans the groups are conditional on,
 * because a {@code @ConditionalOnBean} is only reliable once they have been processed.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AdminProperties
 * @since  0.9.0
 */
@AutoConfiguration(afterName = {
    "dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota.AiQuotaAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.job.jdbc.JdbcJobAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.job.r2dbc.R2dbcJobAutoConfig"
})
@ConditionalOnClass(name = "org.springframework.security.core.Authentication")
@ConditionalOnWebApplication
@EnableConfigurationProperties(AdminProperties.class)
public class AdminAutoConfig {

    /**
     * The helper every route that starts or follows a run shares.
     *
     * @param  properties the settings, whose retention bounds how long a run can be followed.
     * @param  clock      the application's clock, the system UTC clock when there is none.
     * @return            the helper.
     */
    @Bean
    @ConditionalOnMissingBean
    public RunRoutes ultimaNexusRunRoutes(final AdminProperties properties, final ObjectProvider<Clock> clock) {

        return new RunRoutes(clock.getIfAvailable(Clock::systemUTC), properties.runRetention());
    }

    /**
     * The schedule routes on the blocking stack.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnProperty(prefix = "ultima-nexus.admin.schedules", name = AdminProperties.ROLE)
    @ConditionalOnBean(ScheduledTaskPort.class)
    public static class ServletSchedules {

        /**
         * Registers the schedule service.
         *
         * @param  port       the schedules.
         * @param  properties the settings.
         * @param  runs       the rules shared with the routes of the other runs.
         * @param  followers  who names the background work a schedule's run queued.
         * @return            the service.
         */
        @Bean
        @ConditionalOnMissingBean
        public ScheduleAdmin ultimaNexusScheduleAdmin(
            final ScheduledTaskPort port, final AdminProperties properties, final RunRoutes runs,
            final ObjectProvider<RunFollower> followers) {

            return new ScheduleAdmin(port, properties, runs, followers.orderedStream().toList());
        }

        /**
         * Registers the routes.
         *
         * @param  admin      the schedule service.
         * @param  properties the settings.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public ScheduleAdminController ultimaNexusScheduleAdminController(
            final ScheduleAdmin admin, final AdminProperties properties) {

            return new ScheduleAdminController(admin, properties);
        }
    }

    /**
     * The schedule routes on the reactive stack.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnProperty(prefix = "ultima-nexus.admin.schedules", name = AdminProperties.ROLE)
    @ConditionalOnBean(ScheduledTaskPort.class)
    public static class ReactiveSchedules {

        /**
         * Registers the schedule service.
         *
         * @param  port       the schedules.
         * @param  properties the settings.
         * @param  runs       the rules shared with the routes of the other runs.
         * @param  followers  who names the background work a schedule's run queued.
         * @return            the service.
         */
        @Bean
        @ConditionalOnMissingBean
        public ScheduleAdmin ultimaNexusScheduleAdmin(
            final ScheduledTaskPort port, final AdminProperties properties, final RunRoutes runs,
            final ObjectProvider<RunFollower> followers) {

            return new ScheduleAdmin(port, properties, runs, followers.orderedStream().toList());
        }

        /**
         * Registers the routes.
         *
         * @param  admin      the schedule service.
         * @param  properties the settings.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public ReactiveScheduleAdminController ultimaNexusReactiveScheduleAdminController(
            final ScheduleAdmin admin, final AdminProperties properties) {

            return new ReactiveScheduleAdminController(admin, properties);
        }
    }

    /**
     * The quota route on the blocking stack.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(AiQuotaGovernor.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.admin.ai-quota", name = AdminProperties.ROLE)
    @ConditionalOnBean(AiQuotaGovernor.class)
    public static class ServletQuota {

        /**
         * Registers the route.
         *
         * @param  governor   the governor whose status is shown.
         * @param  properties the settings.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public QuotaAdminController ultimaNexusQuotaAdminController(
            final AiQuotaGovernor governor, final AdminProperties properties) {

            return new QuotaAdminController(governor, properties);
        }
    }

    /**
     * The quota route on the reactive stack.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnClass(AiQuotaGovernor.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.admin.ai-quota", name = AdminProperties.ROLE)
    @ConditionalOnBean(AiQuotaGovernor.class)
    public static class ReactiveQuota {

        /**
         * Registers the route.
         *
         * @param  governor   the governor whose status is shown.
         * @param  properties the settings.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public ReactiveQuotaAdminController ultimaNexusReactiveQuotaAdminController(
            final AiQuotaGovernor governor, final AdminProperties properties) {

            return new ReactiveQuotaAdminController(governor, properties);
        }
    }

    /**
     * The job route on the blocking stack.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(JobStatsPort.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.admin.jobs", name = AdminProperties.ROLE)
    @ConditionalOnBean(JobStatsPort.class)
    public static class ServletJobs {

        /**
         * Registers the route.
         *
         * @param  stats      the job statistics.
         * @param  properties the settings.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public JobAdminController ultimaNexusJobAdminController(
            final JobStatsPort stats, final AdminProperties properties) {

            return new JobAdminController(stats, properties);
        }
    }

    /**
     * The job route on the reactive stack.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnClass(ReactiveJobStatsPort.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.admin.jobs", name = AdminProperties.ROLE)
    @ConditionalOnBean(ReactiveJobStatsPort.class)
    public static class ReactiveJobs {

        /**
         * Registers the route.
         *
         * @param  stats      the job statistics.
         * @param  properties the settings.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public ReactiveJobAdminController ultimaNexusReactiveJobAdminController(
            final ReactiveJobStatsPort stats, final AdminProperties properties) {

            return new ReactiveJobAdminController(stats, properties);
        }
    }
}
