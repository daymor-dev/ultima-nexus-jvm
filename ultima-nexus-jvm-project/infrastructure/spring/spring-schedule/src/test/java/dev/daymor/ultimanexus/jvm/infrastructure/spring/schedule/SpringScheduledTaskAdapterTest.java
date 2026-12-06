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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.scheduling.support.PeriodicTrigger;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.SchedulerPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.OverrunPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link SpringScheduledTaskAdapter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SpringScheduledTaskAdapterTest {

    /** The schedule name used across the fixtures. */
    private static final String NAME = "nightly-expiry";

    /** A valid nightly cron expression. */
    private static final String NIGHTLY = "0 0 2 * * *";

    /** The zone the cron fixtures are evaluated in. */
    private static final ZoneId ZONE = ZoneId.of("UTC");

    /** The interval used by the interval-based fixtures. */
    private static final Duration INTERVAL = Duration.ofSeconds(30);

    /** The name of a schedule that is never registered. */
    private static final String ABSENT = "absent";

    /** The name of the first schedule in the ordering fixture. */
    private static final String FIRST = "first";

    /** The name of the second schedule in the ordering fixture. */
    private static final String SECOND = "second";

    /** The event recorded when a principal is bound. */
    private static final String BIND = "bind";

    /** The event recorded when the task runs. */
    private static final String RUN = "run";

    /** The event recorded when a bound principal is released. */
    private static final String RELEASE = "release";

    /** The name of the principal the scheduled runs act as. */
    private static final String HOUSEKEEPER = "housekeeper";

    /** The failure message carried by the throwing fixture. */
    private static final String BOOM = "boom";

    /** How many runs the concurrent-policy fixture expects. */
    private static final int EXPECTED_NESTED_RUNS = 2;

    /** The first invocation, which the failure-injecting stubs throw on. */
    private static final int FIRST_INVOCATION = 1;

    /** The clock the run timestamps are read from. */
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    /** The scheduler the adapter submits triggers to. */
    @Mock
    private TaskScheduler taskScheduler;

    /** The handle returned for each submitted trigger. */
    @Mock
    private ScheduledFuture<Object> future;

    /** Captures the runnable the adapter submits. */
    @Captor
    private ArgumentCaptor<Runnable> taskCaptor;

    /** Captures the trigger the adapter submits. */
    @Captor
    private ArgumentCaptor<Trigger> triggerCaptor;

    /** The adapter under test. */
    private SpringScheduledTaskAdapter adapter;

    @BeforeEach
    void setUp() {

        adapter = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK);
    }

    @Test
    void shouldSubmitCronTriggerWhenDefinitionIsCronBased() {

        givenScheduleAccepted();

        adapter.register(ScheduleDefinition.cron(NAME, NIGHTLY, ZONE, Duration.ZERO), () -> {

            // nothing to do for this assertion
        });

        then(taskScheduler).should().schedule(any(Runnable.class), triggerCaptor.capture());
        assertThat(triggerCaptor.getValue()).isInstanceOf(CronTrigger.class);
    }

    @Test
    void shouldSubmitPeriodicTriggerWhenDefinitionIsIntervalBased() {

        givenScheduleAccepted();

        adapter.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), () -> {

            // nothing to do for this assertion
        });

        then(taskScheduler).should().schedule(any(Runnable.class), triggerCaptor.capture());
        assertThat(triggerCaptor.getValue()).isInstanceOf(PeriodicTrigger.class);
    }

    @Test
    void shouldRunTaskWhenTriggerFires() {

        givenScheduleAccepted();
        final AtomicInteger runs = new AtomicInteger();
        adapter.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), runs::incrementAndGet);

        then(taskScheduler).should().schedule(taskCaptor.capture(), any(Trigger.class));
        taskCaptor.getValue().run();

        assertThat(runs.get()).isEqualTo(1);
    }

    @Test
    void shouldRunTaskAsTheConfiguredPrincipalAndReleaseItAfterwards() {

        givenScheduleAccepted();
        final List<String> events = new ArrayList<>();
        final SchedulerPrincipal principal = new SchedulerPrincipal(HOUSEKEEPER, Set.of("COURIER"));
        final SpringScheduledTaskAdapter acting = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK, bound -> {

            events.add(BIND + " " + bound.name());
            return () -> events.add(RELEASE);
        }, principal);
        acting.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), () -> events.add(RUN));

        acting.runNow(NAME);

        assertThat(events).containsExactly(BIND + " " + HOUSEKEEPER, RUN, RELEASE);
    }

    @Test
    void shouldReleaseThePrincipalWhenTheTaskFails() {

        givenScheduleAccepted();
        final List<String> events = new ArrayList<>();
        final SpringScheduledTaskAdapter acting = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK, bound -> {

            events.add(BIND);
            return () -> events.add(RELEASE);
        }, new SchedulerPrincipal(HOUSEKEEPER, Set.of()));
        acting.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), () -> {

            throw new IllegalStateException(BOOM);
        });

        acting.runNow(NAME);

        assertThat(events).containsExactly(BIND, RELEASE);
    }

    @Test
    void shouldBindNothingWhenNoPrincipalIsConfigured() {

        givenScheduleAccepted();
        final List<String> events = new ArrayList<>();
        final SpringScheduledTaskAdapter acting = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK, bound -> {

            events.add(BIND);
            return InboundTenantBinder.Scope.NONE;
        }, SchedulerPrincipal.anonymous());
        acting.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), () -> events.add(RUN));

        acting.runNow(NAME);

        assertThat(events).containsExactly(RUN);
    }

    @Test
    void shouldListRegisteredSchedulesInRegistrationOrder() {

        givenScheduleAccepted();
        adapter.register(ScheduleDefinition.fixedDelay(FIRST, INTERVAL, Duration.ZERO), noOp());
        adapter.register(ScheduleDefinition.fixedDelay(SECOND, INTERVAL, Duration.ZERO), noOp());

        final List<ScheduleDefinition> schedules = adapter.schedules();

        assertThat(schedules).extracting(ScheduleDefinition::name).containsExactly(FIRST, SECOND);
    }

    @Test
    void shouldCancelPreviousFutureWhenNameReregistered() {

        givenScheduleAccepted();
        adapter.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), noOp());

        adapter.register(ScheduleDefinition.fixedDelay(NAME, Duration.ofMinutes(1), Duration.ZERO), noOp());

        then(future).should().cancel(false);
        assertThat(adapter.schedules()).hasSize(1);
    }

    @Test
    void shouldReportCancelledWhenScheduleWasRegistered() {

        givenScheduleAccepted();
        adapter.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), noOp());

        assertThat(adapter.cancel(NAME)).isTrue();
        assertThat(adapter.schedules()).isEmpty();
    }

    @Test
    void shouldReportNotCancelledWhenScheduleUnknown() {

        assertThat(adapter.cancel(ABSENT)).isFalse();
    }

    @Test
    void shouldReturnEmptyLastRunWhenScheduleUnknown() {

        assertThat(adapter.lastRun(ABSENT)).isEmpty();
    }

    @Test
    void shouldReturnEmptyRunNowWhenScheduleUnknown() {

        assertThat(adapter.runNow(ABSENT)).isEmpty();
    }

    @Test
    void shouldRunImmediatelyAndRecordLastRunWhenRunNowRequested() {

        givenScheduleAccepted();
        final AtomicInteger runs = new AtomicInteger();
        adapter.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), runs::incrementAndGet);

        final ScheduleRun run = adapter.runNow(NAME).orElseThrow();

        assertThat(runs.get()).isEqualTo(1);
        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(adapter.lastRun(NAME)).contains(run);
    }

    @Test
    void shouldRecordFailureWhenTaskThrows() {

        givenScheduleAccepted();
        adapter.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), () -> {

            throw new IllegalStateException(BOOM);
        });

        final ScheduleRun run = adapter.runNow(NAME).orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.FAILED);
        assertThat(run.failureMessage()).isEqualTo(BOOM);
    }

    @Test
    void shouldSkipReentrantRunWhenPolicyIsSkip() {

        givenScheduleAccepted();
        final ScheduleDefinition definition
            = ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO).withOverrunPolicy(OverrunPolicy.SKIP);
        final AtomicInteger runs = new AtomicInteger();
        adapter.register(definition, () -> {

            runs.incrementAndGet();
            adapter.runNow(NAME);
        });

        final ScheduleRun outer = adapter.runNow(NAME).orElseThrow();

        assertThat(runs.get()).isEqualTo(1);
        assertThat(outer.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
    }

    @Test
    void shouldAllowReentrantRunWhenPolicyIsConcurrent() {

        givenScheduleAccepted();
        final AtomicInteger runs = new AtomicInteger();
        adapter.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), () -> {

            if (runs.incrementAndGet() < EXPECTED_NESTED_RUNS) {

                adapter.runNow(NAME);
            }
        });

        adapter.runNow(NAME);

        assertThat(runs.get()).isEqualTo(EXPECTED_NESTED_RUNS);
    }

    private void givenScheduleAccepted() {

        given(taskScheduler.schedule(any(Runnable.class), any(Trigger.class))).willAnswer(invocation -> future);
    }

    private static Runnable noOp() {

        return () -> {

            // nothing to do for this assertion
        };
    }

    /**
     * Clustered-locking behaviour: which runs claim the shared lease,
     * when it is released, and what happens when the lock backend
     * itself fails.
     */
    @Nested
    class ClusteredLockingTest {

        @Test
        void shouldRecordNotOwnedWhenAnotherInstanceHoldsTheLock() {

            givenScheduleAccepted();
            final AtomicInteger runs = new AtomicInteger();
            final SpringScheduledTaskAdapter clustered
                = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK, definition -> Optional.empty());
            clustered.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), runs::incrementAndGet);

            then(taskScheduler).should().schedule(taskCaptor.capture(), any(Trigger.class));
            taskCaptor.getValue().run();

            assertThat(runs.get()).isZero();
            assertThat(clustered.lastRun(NAME)).get()
                .extracting(ScheduleRun::outcome)
                .isEqualTo(ScheduleOutcome.NOT_OWNED);
        }

        @Test
        void shouldReleaseLockWhenRunCompletes() {

            givenScheduleAccepted();
            final AtomicInteger released = new AtomicInteger();
            final SpringScheduledTaskAdapter clustered = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK,
                definition -> Optional.of(released::incrementAndGet));
            clustered.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), noOp());

            then(taskScheduler).should().schedule(taskCaptor.capture(), any(Trigger.class));
            taskCaptor.getValue().run();

            assertThat(released.get()).isEqualTo(1);
        }

        @Test
        void shouldReleaseLockWhenTaskThrows() {

            givenScheduleAccepted();
            final AtomicInteger released = new AtomicInteger();
            final SpringScheduledTaskAdapter clustered = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK,
                definition -> Optional.of(released::incrementAndGet));
            clustered.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), () -> {

                throw new IllegalStateException(BOOM);
            });

            then(taskScheduler).should().schedule(taskCaptor.capture(), any(Trigger.class));
            taskCaptor.getValue().run();

            assertThat(released.get()).isEqualTo(1);
        }

        @Test
        void shouldRunWithoutClaimingTheLockWhenRunNowRequested() {

            givenScheduleAccepted();
            final AtomicInteger runs = new AtomicInteger();
            final SpringScheduledTaskAdapter clustered
                = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK, definition -> Optional.empty());
            clustered.register(ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO), runs::incrementAndGet);

            final ScheduleRun run = clustered.runNow(NAME).orElseThrow();

            assertThat(runs.get()).isEqualTo(1);
            assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        }

        @Test
        void shouldRecordFailureAndKeepFiringWhenTaskThrowsAnError() {

            givenScheduleAccepted();
            final AtomicInteger runs = new AtomicInteger();
            final ScheduleDefinition definition
                = ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO).withOverrunPolicy(OverrunPolicy.SKIP);
            adapter.register(definition, () -> {

                if (runs.incrementAndGet() == FIRST_INVOCATION) {

                    throw new StackOverflowError(BOOM);
                }
            });

            final ScheduleRun first = adapter.runNow(NAME).orElseThrow();
            final ScheduleRun second = adapter.runNow(NAME).orElseThrow();

            assertThat(first.outcome()).isEqualTo(ScheduleOutcome.FAILED);
            assertThat(second.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
            assertThat(runs.get()).isEqualTo(EXPECTED_NESTED_RUNS);
        }

        @Test
        void shouldResetOverrunGuardWhenLockBackendThrowsAnError() {

            givenScheduleAccepted();
            final AtomicInteger acquisitions = new AtomicInteger();
            final SpringScheduledTaskAdapter clustered
                = new SpringScheduledTaskAdapter(taskScheduler, FIXED_CLOCK, definition -> {

                    if (acquisitions.incrementAndGet() == FIRST_INVOCATION) {

                        throw new StackOverflowError(BOOM);
                    }
                    return Optional.of(() -> {

                        // Nothing to release for this assertion.
                    });
                });
            clustered.register(
                ScheduleDefinition.fixedDelay(NAME, INTERVAL, Duration.ZERO).withOverrunPolicy(OverrunPolicy.SKIP),
                noOp());

            then(taskScheduler).should().schedule(taskCaptor.capture(), any(Trigger.class));
            assertThatThrownBy(() -> taskCaptor.getValue().run()).isInstanceOf(StackOverflowError.class);
            taskCaptor.getValue().run();

            assertThat(clustered.lastRun(NAME)).get()
                .extracting(ScheduleRun::outcome)
                .isEqualTo(ScheduleOutcome.SUCCEEDED);
        }
    }
}
