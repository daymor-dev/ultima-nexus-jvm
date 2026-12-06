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
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.SchedulerPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.OverrunPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the publisher-returning task form of {@link SpringScheduledTaskAdapter}, run against a real
 * scheduler so the threads a run touches are observable.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringReactiveScheduledTaskTest {

    /** The schedule name used across the fixtures. */
    private static final String NAME = "token-purge";

    /** A cadence far enough away that only an explicit firing runs the task. */
    private static final ScheduleDefinition HOURLY
        = ScheduleDefinition.fixedDelay(NAME, Duration.ofHours(1), Duration.ofHours(1));

    /** How long a test waits for something that must happen. */
    private static final long WAIT_SECONDS = 5;

    /** The failure message of the erroring publisher. */
    private static final String STORE_FAILURE = "store unreachable";

    /** The failure message of the throwing supplier. */
    private static final String CANNOT_ASSEMBLE = "cannot assemble";

    /** The thread-name prefix of the scheduler under test. */
    private static final String PREFIX = "reactive-schedule-test-";

    /** The scheduler the adapter submits to. */
    private ThreadPoolTaskScheduler scheduler;

    @BeforeEach
    void setUp() {

        scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix(PREFIX);
        scheduler.setPoolSize(2);
        scheduler.initialize();
    }

    @AfterEach
    void tearDown() {

        scheduler.shutdown();
    }

    @Test
    void shouldRecordSucceededRunWhenPublisherCompletes() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final SpringScheduledTaskAdapter adapter = adapter(ScheduleLockPortFixtures.ownEverything());
        adapter.registerReactive(HOURLY, () -> publisher);

        final CompletableFuture<Optional<ScheduleRun>> pending = adapter.runNowAsync(NAME).toCompletableFuture();
        publisher.awaitSubscribed();
        publisher.complete();

        final ScheduleRun run = pending.get(WAIT_SECONDS, TimeUnit.SECONDS).orElseThrow();
        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(adapter.lastRun(NAME)).contains(run);
    }

    @Test
    void shouldNotHoldCallerWhileReactiveRunIsInFlight() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final SpringScheduledTaskAdapter adapter = adapter(ScheduleLockPortFixtures.ownEverything());
        adapter.registerReactive(HOURLY, () -> publisher);

        final CompletableFuture<Optional<ScheduleRun>> pending = adapter.runNowAsync(NAME).toCompletableFuture();
        publisher.awaitSubscribed();

        assertThat(pending).isNotDone();
        assertThat(adapter.lastRun(NAME)).isEmpty();
        publisher.complete();
        pending.get(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    @Test
    void shouldRecordFailedRunWhenPublisherErrors() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final SpringScheduledTaskAdapter adapter = adapter(ScheduleLockPortFixtures.ownEverything());
        adapter.registerReactive(HOURLY, () -> publisher);

        final CompletableFuture<Optional<ScheduleRun>> pending = adapter.runNowAsync(NAME).toCompletableFuture();
        publisher.awaitSubscribed();
        publisher.fail(new IllegalStateException(STORE_FAILURE));

        final ScheduleRun run = pending.get(WAIT_SECONDS, TimeUnit.SECONDS).orElseThrow();
        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.FAILED);
        assertThat(run.failureMessage()).contains(STORE_FAILURE);
    }

    @Test
    void shouldRecordFailedRunWhenSupplierThrows() throws Exception {

        final SpringScheduledTaskAdapter adapter = adapter(ScheduleLockPortFixtures.ownEverything());
        adapter.registerReactive(HOURLY, () -> {

            throw new IllegalArgumentException(CANNOT_ASSEMBLE);
        });

        final ScheduleRun run
            = adapter.runNowAsync(NAME).toCompletableFuture().get(WAIT_SECONDS, TimeUnit.SECONDS).orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.FAILED);
        assertThat(run.failureMessage()).contains(CANNOT_ASSEMBLE);
    }

    @Test
    void shouldCancelSubscriptionAndFailRunWhenPublisherExceedsTimeout() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final SpringScheduledTaskAdapter adapter = new SpringScheduledTaskAdapter(scheduler, Clock.systemUTC(),
            ScheduleLockPortFixtures.ownEverything(), InboundPrincipalBinder.noop(), SchedulerPrincipal.anonymous(),
            new ReactiveSettings(ReactiveInboundPrincipalBinder.noop(), Duration.ofMillis(200)));
        adapter.registerReactive(HOURLY, () -> publisher);

        final ScheduleRun run
            = adapter.runNowAsync(NAME).toCompletableFuture().get(WAIT_SECONDS, TimeUnit.SECONDS).orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.FAILED);
        assertThat(run.failureMessage()).contains("exceeded");
        assertThat(publisher.cancelled()).isTrue();
    }

    @Test
    void shouldSkipSecondRunWhileFirstPublisherIsStillSubscribed() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final SpringScheduledTaskAdapter adapter = adapter(ScheduleLockPortFixtures.ownEverything());
        adapter.registerReactive(HOURLY.withOverrunPolicy(OverrunPolicy.SKIP), () -> publisher);

        final CompletableFuture<Optional<ScheduleRun>> first = adapter.runNowAsync(NAME).toCompletableFuture();
        publisher.awaitSubscribed();
        final ScheduleRun second
            = adapter.runNowAsync(NAME).toCompletableFuture().get(WAIT_SECONDS, TimeUnit.SECONDS).orElseThrow();
        publisher.complete();
        first.get(WAIT_SECONDS, TimeUnit.SECONDS);

        assertThat(second.outcome()).isEqualTo(ScheduleOutcome.SKIPPED);
    }

    @Test
    void shouldHoldClusterLockUntilPublisherTerminatesAndReleaseItOffTheSignalThread() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final RecordingLockPort lockPort = new RecordingLockPort();
        final ScheduledTask task = new ScheduledTask(HOURLY,
            TaskExecution.publisher(() -> publisher, scheduler, Duration.ofSeconds(WAIT_SECONDS)), Clock.systemUTC(),
            lockPort);

        final CompletableFuture<ScheduleRun> pending = task.fire().toCompletableFuture();
        publisher.awaitSubscribed();
        assertThat(lockPort.released()).isEmpty();

        publisher.completeOn("signal-thread");
        final ScheduleRun run = pending.get(WAIT_SECONDS, TimeUnit.SECONDS);
        lockPort.awaitReleased();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(lockPort.releasedOn()).startsWith(PREFIX);
    }

    @Test
    void shouldRecordNotOwnedWithoutSubscribingWhenLockIsRefused() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final ScheduledTask task = new ScheduledTask(HOURLY,
            TaskExecution.publisher(() -> publisher, scheduler, Duration.ofSeconds(WAIT_SECONDS)), Clock.systemUTC(),
            definition -> Optional.empty());

        final ScheduleRun run = task.fire().toCompletableFuture().get(WAIT_SECONDS, TimeUnit.SECONDS);

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.NOT_OWNED);
        assertThat(publisher.subscribed()).isFalse();
    }

    @Test
    void shouldRunThePublisherActingAsTheConfiguredPrincipal() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final AtomicReference<InboundPrincipal> bound = new AtomicReference<>();
        final ReactiveInboundPrincipalBinder binder = new ReactiveInboundPrincipalBinder() {

            @Override
            public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                bound.set(principal);
                return work;
            }
        };
        final SchedulerPrincipal housekeeper = new SchedulerPrincipal("housekeeper", Set.of("ADMIN"));
        final SpringScheduledTaskAdapter adapter = new SpringScheduledTaskAdapter(scheduler, Clock.systemUTC(),
            ScheduleLockPortFixtures.ownEverything(), InboundPrincipalBinder.noop(), housekeeper,
            new ReactiveSettings(binder, Duration.ofSeconds(WAIT_SECONDS)));
        adapter.registerReactive(HOURLY, () -> publisher);

        final CompletableFuture<Optional<ScheduleRun>> pending = adapter.runNowAsync(NAME).toCompletableFuture();
        publisher.awaitSubscribed();
        publisher.complete();
        pending.get(WAIT_SECONDS, TimeUnit.SECONDS);

        assertThat(bound.get()).isEqualTo(housekeeper);
    }

    @Test
    void shouldLeaveThePublisherUnwrappedWhenNoPrincipalIsConfigured() throws Exception {

        final ControlledPublisher publisher = new ControlledPublisher();
        final AtomicBoolean consulted = new AtomicBoolean();
        final ReactiveInboundPrincipalBinder binder = new ReactiveInboundPrincipalBinder() {

            @Override
            public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                consulted.set(true);
                return work;
            }
        };
        final SpringScheduledTaskAdapter adapter = new SpringScheduledTaskAdapter(scheduler, Clock.systemUTC(),
            ScheduleLockPortFixtures.ownEverything(), InboundPrincipalBinder.noop(), SchedulerPrincipal.anonymous(),
            new ReactiveSettings(binder, Duration.ofSeconds(WAIT_SECONDS)));
        adapter.registerReactive(HOURLY, () -> publisher);

        final CompletableFuture<Optional<ScheduleRun>> pending = adapter.runNowAsync(NAME).toCompletableFuture();
        publisher.awaitSubscribed();
        publisher.complete();
        pending.get(WAIT_SECONDS, TimeUnit.SECONDS);

        assertThat(consulted).isFalse();
    }

    @Test
    void shouldWaitForPublisherWhenRunNowIsCalledOnReactiveTask() throws Exception {

        final SpringScheduledTaskAdapter adapter = adapter(ScheduleLockPortFixtures.ownEverything());
        adapter.registerReactive(HOURLY, () -> subscriber -> {

            subscriber.onSubscribe(new NoopSubscription());
            subscriber.onComplete();
        });

        final ScheduleRun run = adapter.runNow(NAME).orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
    }

    @Test
    void shouldAnswerEmptyWhenRunNowAsyncNamesAnUnknownSchedule() throws Exception {

        final SpringScheduledTaskAdapter adapter = adapter(ScheduleLockPortFixtures.ownEverything());

        final Optional<ScheduleRun> run
            = adapter.runNowAsync("absent").toCompletableFuture().get(WAIT_SECONDS, TimeUnit.SECONDS);

        assertThat(run).isEmpty();
    }

    private SpringScheduledTaskAdapter adapter(final ScheduleLockPort lockPort) {

        return new SpringScheduledTaskAdapter(scheduler, Clock.systemUTC(), lockPort);
    }
}
