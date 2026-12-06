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
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.config.TaskManagementConfigUtils;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleKind;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the {@code ultima-nexus.schedule.*} keys reach the registrations the scheduling port accepts, for
 * blocking and publisher tasks alike, and that the publisher form is bounded and acts as the configured principal.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleConfigurationAutoConfigTest {

    /** The schedule the tests register. */
    private static final String NAME = "nightly-expiry";

    /** A cadence far enough away that only an explicit firing runs the task. */
    private static final ScheduleDefinition HOURLY
        = ScheduleDefinition.fixedDelay(NAME, Duration.ofHours(1), Duration.ofHours(1));

    /** The declared cadence, which configuration is expected to replace. */
    private static final ScheduleDefinition DECLARED
        = ScheduleDefinition.cron(NAME, "0 0 2 * * *", ZoneId.of("UTC"), Duration.ZERO);

    /** The delay the configuration sets. */
    private static final Duration CONFIGURED_DELAY = Duration.ofSeconds(15);

    /** Switches scheduling off. */
    private static final String SCHEDULING_DISABLED = "ultima-nexus.schedule.enabled=false";

    /** Switches the task off. */
    private static final String TASK_DISABLED = "ultima-nexus.schedule.tasks.nightly-expiry.enabled=false";

    /** A cadence configuration. */
    private static final String FIXED_DELAY = "ultima-nexus.schedule.tasks.nightly-expiry.fixed-delay=15s";

    /** The runner exercising the scheduling auto-configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ScheduleAutoConfig.class));

    @Test
    void shouldRegisterConfiguredCadenceInsteadOfDeclaredOneWhenBlockingTaskIsConfigured() {

        runner.withPropertyValues(FIXED_DELAY).run(context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);

            port.register(DECLARED, () -> {

                // The task never fires in this test.
            });

            assertThat(port.schedules()).singleElement().satisfies(live -> {

                assertThat(live.kind()).isEqualTo(ScheduleKind.FIXED_DELAY);
                assertThat(live.interval()).isEqualTo(CONFIGURED_DELAY);
            });
        });
    }

    @Test
    void shouldRegisterConfiguredCadenceInsteadOfDeclaredOneWhenPublisherTaskIsConfigured() {

        runner.withPropertyValues(FIXED_DELAY).run(context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);

            port.registerReactive(DECLARED, () -> subscriber -> {

                // The task never fires in this test.
            });

            assertThat(port.schedules()).singleElement()
                .satisfies(live -> assertThat(live.kind()).isEqualTo(ScheduleKind.FIXED_DELAY));
        });
    }

    @Test
    void shouldKeepWhatReportingTaskSaidWithConfiguredRunAndDropItWhenDisabled() {

        final ScheduleRunDetail nothing = ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, Map.of());

        runner.withPropertyValues(FIXED_DELAY).run(context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);

            port.registerReporting(DECLARED, () -> nothing);

            assertThat(port.schedules()).singleElement()
                .satisfies(live -> assertThat(live.interval()).isEqualTo(CONFIGURED_DELAY));
            assertThat(port.runNow(NAME).orElseThrow().detail()).isEqualTo(nothing);
        });
        runner.withPropertyValues(TASK_DISABLED).run(context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);

            port.registerReporting(DECLARED, () -> nothing);

            assertThat(port.schedules()).isEmpty();
        });
    }

    @Test
    void shouldRegisterNothingWhenTheTaskIsDisabled() {

        runner.withPropertyValues(TASK_DISABLED).run(context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);

            port.registerReactive(DECLARED, () -> subscriber -> {

                // The task never fires in this test.
            });

            assertThat(port.schedules()).isEmpty();
            assertThat(port.nextFireTime(NAME)).isEmpty();
        });
    }

    @Test
    void shouldRegisterNothingButKeepThePortWhenSchedulingIsDisabled() {

        runner.withPropertyValues(SCHEDULING_DISABLED).run(context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);

            port.register(DECLARED, () -> {

                // The task never fires in this test.
            });

            assertThat(port.schedules()).isEmpty();
        });
    }

    @Test
    void shouldFailThePublisherRunWhenItOutlivesTheConfiguredRunTimeout() {

        runner.withPropertyValues("ultima-nexus.schedule.run-timeout=200ms").run(context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);
            port.registerReactive(HOURLY, ScheduleConfigurationAutoConfigTest::neverTerminating);

            final ScheduleRun run = port.runNow(NAME).orElseThrow();

            assertThat(run.outcome()).isEqualTo(ScheduleOutcome.FAILED);
        });
    }

    @Test
    void shouldRunThePublisherThroughTheReactiveBinderWhenPrincipalIsConfigured() {

        runner.withUserConfiguration(CountingBinderConfig.class)
            .withPropertyValues("ultima-nexus.schedule.principal.name=housekeeper",
                "ultima-nexus.schedule.principal.roles=ADMIN")
            .run(context -> {

                final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);
                port.registerReactive(HOURLY, ScheduleConfigurationAutoConfigTest::completing);

                port.runNow(NAME);

                assertThat(context.getBean(CountingBinderConfig.class).bound).hasValue(1);
            });
    }

    @Test
    void shouldEnableSpringSchedulingWithoutTheApplicationDeclaringIt() {

        runner.run(
            context -> assertThat(context).hasBean(TaskManagementConfigUtils.SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME));
    }

    @Test
    void shouldNotEnableSpringSchedulingWhenSchedulingIsDisabled() {

        runner.withPropertyValues(SCHEDULING_DISABLED)
            .run(context -> assertThat(context)
                .doesNotHaveBean(TaskManagementConfigUtils.SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME));
    }

    private static Flow.Publisher<Object> neverTerminating() {

        return subscriber -> subscriber.onSubscribe(new NoDemandSubscription());
    }

    private static Flow.Publisher<Object> completing() {

        return subscriber -> {

            subscriber.onSubscribe(new NoDemandSubscription());
            subscriber.onComplete();
        };
    }

    /** A subscription to a publisher that emits nothing. */
    private static final class NoDemandSubscription implements Flow.Subscription {

        @Override
        public void request(final long count) {

            // Nothing is emitted.
        }

        @Override
        public void cancel() {

            // Nothing is held.
        }
    }

    /** Registers a reactive binder counting how often the configured principal is bound. */
    @Configuration(proxyBeanMethods = false)
    static class CountingBinderConfig {

        /** How many publishers were bound. */
        final AtomicInteger bound = new AtomicInteger();

        @Bean
        ReactiveInboundPrincipalBinder countingBinder() {

            return new ReactiveInboundPrincipalBinder() {

                @Override
                public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                    bound.incrementAndGet();
                    return work;
                }
            };
        }
    }
}
