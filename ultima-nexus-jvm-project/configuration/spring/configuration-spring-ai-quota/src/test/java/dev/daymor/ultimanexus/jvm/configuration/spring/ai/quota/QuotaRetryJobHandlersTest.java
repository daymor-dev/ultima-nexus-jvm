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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryAtException;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.ReactiveJobWorker;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorker;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.mock;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.timeout;

/**
 * Proves a job handler that lets {@link QuotaExhausted} propagate is retried at the instant the quota opens, on the
 * reactive (R2DBC) worker and on the blocking worker, and that the refused attempt counts against the budget.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class QuotaRetryJobHandlersTest {

    /** The reason the retry notices carry. */
    private static final String SPENT = "spent";

    /** The notice as the tests record it. */
    private static final String SPENT_AT = "spent@";

    /** The instant the workers' clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The instant the quota opens. */
    private static final Instant RESUME = NOW.plus(Duration.ofHours(7));

    /** The declared kind. */
    private static final String KIND = "track.transcribe";

    /** How long a verification waits for an attempt running on another thread. */
    private static final long WAIT_MILLIS = 5_000L;

    /** The attempt budget of the default retry schedule. */
    private static final int DEFAULT_ATTEMPTS = 5;

    /** The refusal every handler lets propagate. */
    private static final QuotaExhausted REFUSAL = new QuotaExhausted("every model is spent", RESUME);

    /** The reason the job records for the refusal: its key, then its message. */
    private static final String REFUSAL_REASON
        = "[ultima-nexus.run.failure.ai-quota-exhausted] " + REFUSAL.getMessage();

    /** Settings that never poll on their own, so each test drives the polls. */
    private static final JobWorkerSettings SETTINGS = new JobWorkerSettings(Duration.ofHours(1), Duration.ofHours(1),
        Duration.ofMinutes(1), Duration.ofDays(7), Duration.ofSeconds(5));

    /** The bean name the container passes. */
    private static final String HANDLER = "handler";

    /** The wrapper under test, as the container applies it. */
    private final QuotaRetryJobHandlers processor = new QuotaRetryJobHandlers();

    /** The worker a test started, stopped after it. */
    private @Nullable Runnable stopWorker;

    @AfterEach
    void stopStartedWorker() {

        if (stopWorker != null) {

            stopWorker.run();
        }
    }

    @Test
    void shouldRetryTheJobAtResumeAtWhenTheReactiveHandlerSignalsTheRefusal() {

        final ReactiveJobStorePort store = reactiveStore(claimAt(1));
        final ReactiveJobHandler handler = reactiveHandler(() -> Mono.error(REFUSAL));

        final ReactiveJobWorker worker = startReactive(store, handler);
        worker.poll().block();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(claimAt(1), RESUME, REFUSAL_REASON, NOW);
    }

    @Test
    void shouldGiveTheJobUpWhenTheRefusedAttemptWasTheLastOfItsBudget() {

        final ReactiveJobStorePort store = reactiveStore(claimAt(DEFAULT_ATTEMPTS));
        final ReactiveJobHandler handler = reactiveHandler(() -> Mono.error(REFUSAL));

        final ReactiveJobWorker worker = startReactive(store, handler);
        worker.poll().block();

        then(store).should(timeout(WAIT_MILLIS)).giveUp(claimAt(DEFAULT_ATTEMPTS), REFUSAL_REASON, NOW);
    }

    @Test
    void shouldRetryTheJobAtResumeAtWhenTheBlockingHandlerThrowsTheRefusal() {

        final JobStorePort store = blockingStore(claimAt(1));
        final JobHandler handler = blockingHandler(() -> {

            throw REFUSAL;
        });

        final JobWorker worker = startBlocking(store, handler);
        worker.poll();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(claimAt(1), RESUME, REFUSAL_REASON, NOW);
    }

    @Test
    void shouldLeaveOtherFailuresUntouchedWhenTheHandlerThrowsSomethingElse() {

        final IllegalStateException broken = new IllegalStateException("broken");
        final JobHandler handler = (JobHandler) processor.postProcessAfterInitialization(blockingHandler(() -> {

            throw broken;
        }), HANDLER);

        assertThatThrownBy(() -> handler.handle(claimAt(1).job())).isSameAs(broken);
    }

    @Test
    void shouldKeepTheRefusalAsTheCauseWhenItIsMappedToRetry() {

        final JobHandler handler = (JobHandler) processor.postProcessAfterInitialization(blockingHandler(() -> {

            throw REFUSAL;
        }), HANDLER);

        assertThatThrownBy(() -> handler.handle(claimAt(1).job())).isInstanceOf(JobRetryAtException.class)
            .hasCause(REFUSAL)
            .satisfies(failure -> assertThat(((JobRetryAtException) failure).retryAt()).isEqualTo(RESUME));
    }

    @Test
    void shouldNotWrapTheHandlerTwiceWhenItIsProcessedAgain() {

        final Object once = processor.postProcessAfterInitialization(blockingHandler(() -> {}), HANDLER);

        assertThat(processor.postProcessAfterInitialization(once, HANDLER)).isSameAs(once);
    }

    @Test
    void shouldPassTheRetryNoticeOnToTheWrappedBlockingHandler() {

        final List<String> reasons = new ArrayList<>();
        final JobHandler inner = new JobHandler() {

            @Override
            public JobDefinition definition() {

                return JobDefinition.of(KIND);
            }

            @Override
            public void handle(final Job job) {

                // Never run in this test.
            }

            @Override
            public void onRetry(final Job job, final String reason, final Instant retryAt) {

                reasons.add(reason + "@" + retryAt);
            }
        };
        final JobHandler wrapped = (JobHandler) processor.postProcessAfterInitialization(inner, HANDLER);

        wrapped.onRetry(claimAt(1).job(), SPENT, RESUME);

        assertThat(reasons).containsExactly(SPENT_AT + RESUME);
    }

    @Test
    void shouldPassTheRetryNoticeOnToTheWrappedReactiveHandler() {

        final List<String> reasons = new ArrayList<>();
        final ReactiveJobHandler inner = new ReactiveJobHandler() {

            @Override
            public JobDefinition definition() {

                return JobDefinition.of(KIND);
            }

            @Override
            public Flow.Publisher<Void> handle(final Job job) {

                return flow(Mono.<Void>empty());
            }

            @Override
            public Flow.Publisher<Void> onRetry(final Job job, final String reason, final Instant retryAt) {

                reasons.add(reason + "@" + retryAt);
                return flow(Mono.<Void>empty());
            }
        };
        final ReactiveJobHandler wrapped
            = (ReactiveJobHandler) processor.postProcessAfterInitialization(inner, HANDLER);

        JdkFlowAdapter.flowPublisherToFlux(wrapped.onRetry(claimAt(1).job(), SPENT, RESUME)).then().block();

        assertThat(reasons).containsExactly(SPENT_AT + RESUME);
    }

    private ReactiveJobWorker startReactive(final ReactiveJobStorePort store, final ReactiveJobHandler handler) {

        final ReactiveJobHandler wrapped = (ReactiveJobHandler) processor.postProcessAfterInitialization(handler, "h");
        final ReactiveJobWorker worker = new ReactiveJobWorker(store, List.of(wrapped), SETTINGS,
            Clock.fixed(NOW, ZoneOffset.UTC), ObservationRegistry.NOOP, JobTenants.none());
        worker.start();
        stopWorker = worker::stop;

        return worker;
    }

    private JobWorker startBlocking(final JobStorePort store, final JobHandler handler) {

        final JobHandler wrapped = (JobHandler) processor.postProcessAfterInitialization(handler, "h");
        final JobWorker worker = new JobWorker(store, List.of(wrapped), SETTINGS, Clock.fixed(NOW, ZoneOffset.UTC),
            ObservationRegistry.NOOP, JobTenants.none());
        worker.start();
        stopWorker = worker::stop;

        return worker;
    }

    private static JobClaim claimAt(final int attempts) {

        return new JobClaim(
            new Job("job-1", JobRequest.of(KIND, "track-1", "file-1"), JobState.RUNNING, attempts, null, NOW, NOW),
            "token-1");
    }

    private static ReactiveJobStorePort reactiveStore(final JobClaim claim) {

        final ReactiveJobStorePort store = mock(ReactiveJobStorePort.class);
        given(store.purgeFinished(any())).willReturn(flow(Mono.just(0L)));
        given(store.supersedeWaiting(any())).willReturn(flow(Mono.just(0L)));
        given(store.recoverExpired(anyString(), anyInt(), any())).willReturn(flow(Flux.<Job>empty()));
        given(store.claim(eq(KIND), anyInt(), eq(NOW), any())).willReturn(flow(Flux.just(claim)));
        given(store.retryLater(eq(claim), any(), anyString(), eq(NOW))).willReturn(flow(Mono.just(true)));
        given(store.giveUp(eq(claim), anyString(), eq(NOW))).willReturn(flow(Mono.just(true)));

        return store;
    }

    private static JobStorePort blockingStore(final JobClaim claim) {

        final JobStorePort store = mock(JobStorePort.class);
        given(store.claim(eq(KIND), anyInt(), eq(NOW), any())).willReturn(List.of(claim));
        given(store.retryLater(eq(claim), any(), anyString(), eq(NOW))).willReturn(true);

        return store;
    }

    private static <T> Flow.Publisher<T> flow(final Flux<T> source) {

        return JdkFlowAdapter.publisherToFlowPublisher(source);
    }

    private static <T> Flow.Publisher<T> flow(final Mono<T> source) {

        return JdkFlowAdapter.publisherToFlowPublisher(source);
    }

    private static ReactiveJobHandler reactiveHandler(final Supplier<Mono<Void>> behaviour) {

        return new ReactiveJobHandler() {

            @Override
            public JobDefinition definition() {

                return JobDefinition.of(KIND);
            }

            @Override
            public Flow.Publisher<Void> handle(final Job job) {

                return flow(behaviour.get());
            }
        };
    }

    private static JobHandler blockingHandler(final Runnable behaviour) {

        return new JobHandler() {

            @Override
            public JobDefinition definition() {

                return JobDefinition.of(KIND);
            }

            @Override
            public void handle(final Job job) {

                behaviour.run();
            }
        };
    }
}
