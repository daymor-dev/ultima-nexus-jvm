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

package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.SchedulerPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests proving the scheduling auto-configuration makes a scheduled run act as the principal the deployment
 * configured.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchedulePrincipalAutoConfigTest {

    /** The schedule the tests register. */
    private static final String NAME = "housekeeping";

    /** The configured principal's name. */
    private static final String PRINCIPAL_NAME = "housekeeper";

    /** The configured principal's role. */
    private static final String ROLE = "COURIER";

    /** The property configuring the principal's name. */
    private static final String NAME_PROPERTY = "ultima-nexus.schedule.principal.name=" + PRINCIPAL_NAME;

    /** The property configuring the principal's role. */
    private static final String ROLES_PROPERTY = "ultima-nexus.schedule.principal.roles=" + ROLE;

    /** The runner exercising the scheduling auto-configuration with a recording principal binder. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ScheduleAutoConfig.class))
            .withUserConfiguration(RecordingBinderConfig.class);

    @Test
    void shouldContributeThePrincipalConfiguredForScheduledRuns() {

        runner.withPropertyValues(NAME_PROPERTY, ROLES_PROPERTY)
            .run(context -> assertThat(context.getBean(SchedulerPrincipal.class))
                .isEqualTo(new SchedulerPrincipal(PRINCIPAL_NAME, Set.of(ROLE))));
    }

    @Test
    void shouldContributeRolelessPrincipalWhenNoneIsConfigured() {

        runner.run(
            context -> assertThat(context.getBean(SchedulerPrincipal.class)).isEqualTo(SchedulerPrincipal.anonymous()));
    }

    @Test
    void shouldRunTheScheduleAsTheConfiguredPrincipal() {

        runner.withPropertyValues(NAME_PROPERTY, ROLES_PROPERTY).run(context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);
            final List<String> actingDuringRun = new ArrayList<>();
            final List<String> bound = context.getBean(RecordingBinderConfig.class).bound;
            port.register(ScheduleDefinition.fixedDelay(NAME, Duration.ofHours(1), Duration.ofHours(1)),
                () -> actingDuringRun.addAll(bound));

            port.runNow(NAME);

            assertThat(actingDuringRun).containsExactly(PRINCIPAL_NAME);
            assertThat(bound).isEmpty();
        });
    }

    /** Registers a binder recording which principal is bound while a run is in flight. */
    @Configuration(proxyBeanMethods = false)
    static class RecordingBinderConfig {

        /** The principals currently bound. */
        final List<String> bound = new ArrayList<>();

        @Bean
        InboundPrincipalBinder recordingBinder() {

            return (final InboundPrincipal principal) -> {

                bound.add(principal.name());
                return () -> bound.remove(principal.name());
            };
        }
    }
}
