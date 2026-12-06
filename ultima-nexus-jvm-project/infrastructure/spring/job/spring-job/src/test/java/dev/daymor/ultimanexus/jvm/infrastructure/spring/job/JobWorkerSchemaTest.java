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
import java.util.concurrent.CopyOnWriteArrayList;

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
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.DirectoryTenantRuns;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.timeout;

/**
 * Unit tests for a {@link JobWorker} of an application whose tenants each keep a queue in a schema of their own: a
 * poll covers every queue, and each outcome is recorded in the queue the job came from.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JobWorkerSchemaTest {

    /** The instant the worker's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The declared kind. */
    private static final String KIND = "report.render";

    /** The per-attempt deadline of the kind. */
    private static final Duration DEADLINE = Duration.ofSeconds(5);

    /** How long a test waits for work on another thread. */
    private static final long WAIT_MILLIS = 5_000L;

    /** The first tenant. */
    private static final String ACME = "acme";

    /** The second tenant. */
    private static final String GLOBEX = "globex";

    /** What a poll with no tenant bound reads as. */
    private static final String NONE = "none";

    /** Settings that never poll on their own, so each test drives the polls. */
    private static final JobWorkerSettings SETTINGS = new JobWorkerSettings(Duration.ofHours(1), Duration.ofHours(1),
        Duration.ofMinutes(1), Duration.ofDays(7), Duration.ofSeconds(5));

    /** The tenant seam the worker binds through. */
    private final ThreadTenantContext tenantContext = new ThreadTenantContext();

    /** The tenant bound at each claim, in order. */
    private final List<String> claimedAs = new CopyOnWriteArrayList<>();

    /** The tenant bound when an outcome was recorded. */
    private final List<String> recordedAs = new CopyOnWriteArrayList<>();

    /** The store the worker records through. */
    @Mock
    private JobStorePort store;

    /** The worker a test started, stopped after it. */
    private @Nullable JobWorker started;

    @AfterEach
    void tearDown() {

        if (started != null) {

            started.stop();
        }
    }

    @Test
    void shouldPollTheDefaultQueueAndThenTheQueueOfEachTenant() {

        given(store.claim(eq(KIND), anyInt(), any(), any())).willAnswer(call -> {

            claimedAs.add(boundTenant());
            return List.of();
        });

        worker(true).poll();

        assertThat(claimedAs).containsExactly(NONE, ACME, GLOBEX);
        assertThat(tenantContext.getCurrentTenant()).isEmpty();
    }

    @Test
    void shouldPollOneQueueWhenNoTenantKeepsItsOwn() {

        given(store.claim(eq(KIND), anyInt(), any(), any())).willAnswer(call -> {

            claimedAs.add(boundTenant());
            return List.of();
        });

        worker(false).poll();

        assertThat(claimedAs).containsExactly(NONE);
    }

    @Test
    void shouldRecordTheOutcomeInTheQueueOfTheJobsTenant() {

        final JobClaim claim = new JobClaim(
            new Job("job-1", JobRequest.of(KIND, "r-1", "{}").underTenant(ACME), JobState.RUNNING, 1, null, NOW, NOW),
            "token-1");
        given(store.claim(eq(KIND), anyInt(), any(), any())).willAnswer(call -> {

            if (ACME.equals(boundTenant())) {

                return List.of(claim);
            }
            return List.of();
        });
        given(store.complete(claim, NOW)).willAnswer(call -> {

            recordedAs.add(boundTenant());
            return true;
        });

        worker(true).poll();

        then(store).should(timeout(WAIT_MILLIS)).complete(claim, NOW);
        assertThat(recordedAs).containsExactly(ACME);
    }

    private JobWorker worker(final boolean perTenantQueues) {

        final @Nullable TenantRuns runs;

        if (perTenantQueues) {

            runs = new DirectoryTenantRuns(() -> List.of(ACME, GLOBEX), tenantContext);
        } else {

            runs = null;
        }
        final JobWorker worker = new JobWorker(store, List.of(new Quiet()), SETTINGS, Clock.fixed(NOW, ZoneOffset.UTC),
            ObservationRegistry.NOOP, JobTenants.of(tenantContext), runs);
        worker.start();
        started = worker;
        return worker;
    }

    private String boundTenant() {

        final @Nullable String tenant = tenantContext.getCurrentTenantId();

        if (tenant == null) {

            return NONE;
        }
        return tenant;
    }

    /** A handler of the test kind that does nothing. */
    private static final class Quiet implements JobHandler {

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(DEADLINE);
        }

        @Override
        public void handle(final Job job) {

            // nothing to do
        }
    }
}
