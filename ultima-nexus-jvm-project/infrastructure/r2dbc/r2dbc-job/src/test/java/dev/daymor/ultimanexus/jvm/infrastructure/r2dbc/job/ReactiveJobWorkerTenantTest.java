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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.util.context.ContextView;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobReason;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.timeout;

/**
 * Unit tests for the tenant a {@link ReactiveJobWorker} runs each job under.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveJobWorkerTenantTest {

    /** The instant the worker's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The declared kind. */
    private static final String KIND = "track.transcode";

    /** The per-attempt deadline of the kind. */
    private static final Duration DEADLINE = Duration.ofSeconds(5);

    /** How long past the deadline a claim lasts. */
    private static final Duration GRACE = Duration.ofMinutes(1);

    /** How long finished jobs are kept. */
    private static final Duration RETENTION = Duration.ofDays(7);

    /** How long a test waits for an attempt running on its own thread. */
    private static final long WAIT_MILLIS = 5_000L;

    /** The attempt budget of the default retry schedule. */
    private static final int DEFAULT_ATTEMPTS = 5;

    /** The tenant a job was enqueued under. */
    private static final String ACME = "acme";

    /** Settings that never poll on their own, so each test drives the polls. */
    private static final JobWorkerSettings SETTINGS
        = new JobWorkerSettings(Duration.ofHours(1), Duration.ofHours(1), GRACE, RETENTION, Duration.ofSeconds(5));

    /** The thread-confined tenant seam. */
    private final ThreadTenantContext tenantContext = new ThreadTenantContext();

    /** The store the worker records through. */
    @Mock
    private ReactiveJobStorePort store;

    /** The worker a test started, stopped after it. */
    private @Nullable ReactiveJobWorker started;

    private static JobClaim claimOf(final @Nullable String tenant) {

        return new JobClaim(new Job("job-1", JobRequest.of(KIND, "track-1", "file-1").underTenant(tenant),
            JobState.RUNNING, 1, null, NOW, NOW), "token-1");
    }

    @BeforeEach
    void givenAnEmptyQueue() {

        given(store.purgeFinished(NOW.minus(RETENTION))).willReturn(StoreAnswers.noRows());
        given(store.supersedeWaiting(NOW)).willReturn(StoreAnswers.noRows());
    }

    @AfterEach
    void tearDown() {

        if (started != null) {

            started.stop();
        }
        tenantContext.clear();
    }

    @Test
    void shouldRunTheHandlerUnderTheTenantTheJobWasEnqueuedUnderInItsContextAndOnItsThread() throws Exception {

        final TenantProbe probe = new TenantProbe(tenantContext);
        final JobClaim claim = claimOf(ACME);
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(StoreAnswers.noJobs());
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(StoreAnswers.claimed(claim));
        given(store.complete(claim, NOW)).willReturn(StoreAnswers.recorded());

        startWith(probe).poll().block();

        assertThat(probe.assembled.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).contains(ACME);
        assertThat(probe.carried.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).contains(ACME);
        then(store).should(timeout(WAIT_MILLIS)).complete(claim, NOW);
    }

    @Test
    void shouldRunTheHandlerWithNoTenantWhenTheJobWasEnqueuedWithNone() throws Exception {

        final TenantProbe probe = new TenantProbe(tenantContext);
        final JobClaim claim = claimOf(null);
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(StoreAnswers.noJobs());
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(StoreAnswers.claimed(claim));
        given(store.complete(claim, NOW)).willReturn(StoreAnswers.recorded());

        startWith(probe).poll().block();

        assertThat(probe.assembled.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isEmpty();
        assertThat(probe.carried.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isEmpty();
        then(store).should(timeout(WAIT_MILLIS)).complete(claim, NOW);
    }

    @Test
    void shouldTellRecoveredGiveUpUnderTheJobsTenant() throws Exception {

        final TenantProbe probe = new TenantProbe(tenantContext);
        final Job abandoned = new Job("job-9", JobRequest.of(KIND, "track-9", "file-9").underTenant(ACME),
            JobState.FAILED, DEFAULT_ATTEMPTS, JobReason.ABANDONED.text(), NOW, NOW);
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(StoreAnswers.recovered(abandoned));
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(StoreAnswers.claimed());

        startWith(probe).poll().block();

        assertThat(probe.givenUp.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).contains(ACME);
        assertThat(tenantContext.getCurrentTenant()).isEmpty();
    }

    private ReactiveJobWorker startWith(final ReactiveJobHandler handler) {

        final ReactiveJobWorker worker = new ReactiveJobWorker(store, List.of(handler), SETTINGS,
            StoreAnswers.fixedAt(NOW), ObservationRegistry.NOOP, JobTenants.of(tenantContext));
        worker.start();
        started = worker;
        return worker;
    }

    /** A handler recording the tenant its work is assembled under, carries, and its give-up sees. */
    private static final class TenantProbe implements ReactiveJobHandler {

        /** The tenant bound on the thread while the handler assembled its work. */
        private final CompletableFuture<Optional<String>> assembled = new CompletableFuture<>();

        /** The tenant the work's context carried. */
        private final CompletableFuture<Optional<String>> carried = new CompletableFuture<>();

        /** The tenant the give-up callback's context carried. */
        private final CompletableFuture<Optional<String>> givenUp = new CompletableFuture<>();

        /** The tenant seam the probe reads. */
        private final ThreadTenantContext context;

        TenantProbe(final ThreadTenantContext tenantContext) {

            this.context = tenantContext;
        }

        private static Optional<String> tenantOf(final ContextView view) {

            return view.<String>getOrEmpty(TenantPropagation.CONTEXT_KEY);
        }

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(DEADLINE);
        }

        @Override
        public Flow.Publisher<Void> handle(final Job job) {

            assembled.complete(Optional.ofNullable(context.getCurrentTenantId()));
            return ReactorFlow
                .toFlow(Mono.deferContextual(view -> Mono.fromRunnable(() -> carried.complete(tenantOf(view)))));
        }

        @Override
        public Flow.Publisher<Void> onGiveUp(final Job job, final String reason) {

            return ReactorFlow
                .toFlow(Mono.deferContextual(view -> Mono.fromRunnable(() -> givenUp.complete(tenantOf(view)))));
        }
    }
}
