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

package dev.daymor.ultimanexus.jvm.configuration.spring.job;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving {@link JobSupportAutoConfig} binds the worker
 * settings from {@code ultima-nexus.job.*} with their defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobSupportAutoConfigTest {

    /** The default settings, as the properties declare them. */
    private static final JobWorkerSettings DEFAULTS = new JobWorkerSettings(Duration.ofSeconds(2),
        Duration.ofSeconds(5), Duration.ofMinutes(1), Duration.ofDays(7), Duration.ofSeconds(10));

    /** A poll interval an operator might configure. */
    private static final Duration QUARTER_SECOND = Duration.ofMillis(250);

    /** Boot-context runner with the shared job wiring. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(JobSupportAutoConfig.class));

    @Test
    void shouldApplyTheDefaultsWhenNothingIsConfigured() {

        runner.run(context -> assertThat(context.getBean(JobWorkerSettings.class)).isEqualTo(DEFAULTS));
    }

    @Test
    void shouldBindThePollIntervalWhenConfigured() {

        runner.withPropertyValues("ultima-nexus.job.poll-interval=250ms")
            .run(context -> assertThat(context.getBean(JobWorkerSettings.class).pollInterval())
                .isEqualTo(QUARTER_SECOND));
    }

    @Test
    void shouldInitializeTheSchemaByDefault() {

        runner.run(context -> assertThat(context.getBean(JobProperties.class).initializeSchema()).isTrue());
    }

    @Test
    void shouldBindTheSchemaSwitchWhenConfigured() {

        runner.withPropertyValues("ultima-nexus.job.initialize-schema=false")
            .run(context -> assertThat(context.getBean(JobProperties.class).initializeSchema()).isFalse());
    }

    @Test
    void shouldRecordJobsUnderTheBoundTenantWhenTheTenancyRuntimeIsOn() {

        final FixedTenantContext tenantContext = new FixedTenantContext();

        runner.withBean(TenantContext.class, () -> tenantContext)
            .run(context -> assertThat(context.getBean(JobTenants.class).current()).isEqualTo(FixedTenantContext.ACME));
    }

    @Test
    void shouldRecordNoTenantWhenTheTenancyRuntimeIsOff() {

        runner.run(context -> assertThat(context.getBean(JobTenants.class)).isSameAs(JobTenants.none()));
    }

    /** A tenant seam with one tenant always bound. */
    private static final class FixedTenantContext implements TenantContext {

        /** The bound tenant. */
        private static final String ACME = "acme";

        @Override
        public void set(final Object tenant) {

            // The bound tenant never changes in this test.
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.of(ACME);
        }

        @Override
        public void clear() {

            // The bound tenant never changes in this test.
        }
    }
}
