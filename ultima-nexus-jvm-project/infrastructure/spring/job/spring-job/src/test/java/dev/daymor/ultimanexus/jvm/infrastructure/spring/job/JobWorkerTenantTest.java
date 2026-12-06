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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.timeout;

/**
 * Unit tests for the tenant a {@link JobWorker} runs each job under.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JobWorkerTenantTest {

    /** The instant the worker's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The declared kind. */
    private static final String KIND = "report.render";

    /** The per-attempt deadline of the kind. */
    private static final Duration DEADLINE = Duration.ofSeconds(5);

    /** How long past the deadline a claim lasts. */
    private static final Duration GRACE = Duration.ofMinutes(1);

    /** How long a test waits for an attempt running on its own thread. */
    private static final long WAIT_MILLIS = 5_000L;

    /** The tenant a job was enqueued under. */
    private static final String ACME = "acme";

    /** The tenant the polling thread happens to hold. */
    private static final String GLOBEX = "globex";

    /** The attempt budget of the default retry schedule. */
    private static final int DEFAULT_ATTEMPTS = 5;

    /** Why a give-up is recorded. */
    private static final String BROKEN = "renderer unavailable";

    /** Settings that never poll on their own, so each test drives the polls. */
    private static final JobWorkerSettings SETTINGS = new JobWorkerSettings(Duration.ofHours(1), Duration.ofHours(1),
        GRACE, Duration.ofDays(7), Duration.ofSeconds(5));

    /** The tenant seam the worker binds through. */
    private final ThreadTenantContext tenantContext = new ThreadTenantContext();

    /** The store the worker records through. */
    @Mock
    private JobStorePort store;

    /** The worker a test started, stopped after it. */
    private @Nullable JobWorker started;

    private static JobClaim claimOf(final @Nullable String tenant) {

        return new JobClaim(new Job("job-1", JobRequest.of(KIND, "report-1", "{}").underTenant(tenant),
            JobState.RUNNING, 1, null, NOW, NOW), "token-1");
    }

    @AfterEach
    void tearDown() {

        if (started != null) {

            started.stop();
        }
        tenantContext.clear();
    }

    @Test
    void shouldRunTheHandlerUnderTheTenantTheJobWasEnqueuedUnder() throws Exception {

        final TenantProbe probe = new TenantProbe(tenantContext, false);
        final JobClaim claim = claimOf(ACME);
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(List.of(claim));
        given(store.complete(claim, NOW)).willReturn(true);
        final JobWorker worker = startWith(probe);

        worker.poll();

        assertThat(probe.handled.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).contains(ACME);
        then(store).should(timeout(WAIT_MILLIS)).complete(claim, NOW);
    }

    @Test
    void shouldRunTheHandlerWithNoTenantWhenTheJobWasEnqueuedWithNone() throws Exception {

        final TenantProbe probe = new TenantProbe(tenantContext, false);
        final JobClaim claim = claimOf(null);
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(List.of(claim));
        given(store.complete(claim, NOW)).willReturn(true);
        final JobWorker worker = startWith(probe);

        worker.poll();

        assertThat(probe.handled.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isEmpty();
        then(store).should(timeout(WAIT_MILLIS)).complete(claim, NOW);
    }

    @Test
    void shouldTellTheGiveUpUnderTheJobsTenantWhenTheAttemptFailsForGood() throws Exception {

        final TenantProbe probe = new TenantProbe(tenantContext, true);
        final JobClaim claim = claimOf(ACME);
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(List.of(claim));
        given(store.giveUp(claim, BROKEN, NOW)).willReturn(true);
        final JobWorker worker = startWith(probe);

        worker.poll();

        assertThat(probe.givenUp.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).contains(ACME);
    }

    @Test
    void shouldTellRecoveredGiveUpUnderTheJobsTenantAndGiveThePollingThreadItsOwnBack() throws Exception {

        final TenantProbe probe = new TenantProbe(tenantContext, false);
        final Job abandoned = new Job("job-9", JobRequest.of(KIND, "report-9", "{}").underTenant(ACME), JobState.FAILED,
            DEFAULT_ATTEMPTS, JobReason.ABANDONED.text(), NOW, NOW);
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(List.of(abandoned));
        final JobWorker worker = startWith(probe);
        tenantContext.set(GLOBEX);

        worker.poll();

        assertThat(probe.givenUp.get(WAIT_MILLIS, TimeUnit.MILLISECONDS)).contains(ACME);
        assertThat(tenantContext.getCurrentTenantId()).isEqualTo(GLOBEX);
    }

    @Test
    void shouldRecordJobOfTenantFailedWhenTheTenancyRuntimeIsOff() throws Exception {

        final TenantProbe probe = new TenantProbe(tenantContext, false);
        final JobClaim claim = claimOf(ACME);
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(List.of(claim));
        final JobWorker worker = new JobWorker(store, List.of(probe), SETTINGS, Clock.fixed(NOW, ZoneOffset.UTC),
            ObservationRegistry.NOOP, JobTenants.none());
        worker.start();
        started = worker;

        worker.poll();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(eq(claim), any(), contains("tenancy runtime"), eq(NOW));
        assertThat(probe.handled).isNotDone();
    }

    private JobWorker startWith(final JobHandler handler) {

        final JobWorker worker = new JobWorker(store, List.of(handler), SETTINGS, Clock.fixed(NOW, ZoneOffset.UTC),
            ObservationRegistry.NOOP, JobTenants.of(tenantContext));
        worker.start();
        started = worker;
        return worker;
    }

    /** A handler of the test kind recording the tenant its attempt and its give-up callback see. */
    private static final class TenantProbe implements JobHandler {

        /** The tenant the attempt saw. */
        private final CompletableFuture<Optional<String>> handled = new CompletableFuture<>();

        /** The tenant the give-up callback saw. */
        private final CompletableFuture<Optional<String>> givenUp = new CompletableFuture<>();

        /** The tenant seam the probe reads. */
        private final ThreadTenantContext context;

        /** Whether the attempt fails for good. */
        private final boolean failing;

        TenantProbe(final ThreadTenantContext tenantContext, final boolean failsForGood) {

            this.context = tenantContext;
            this.failing = failsForGood;
        }

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(DEADLINE);
        }

        @Override
        public void handle(final Job job) {

            handled.complete(Optional.ofNullable(context.getCurrentTenantId()));

            if (failing) {

                throw new NonRetryableJobException(BROKEN);
            }
        }

        @Override
        public void onGiveUp(final Job job, final String reason) {

            givenUp.complete(Optional.ofNullable(context.getCurrentTenantId()));
        }
    }
}
