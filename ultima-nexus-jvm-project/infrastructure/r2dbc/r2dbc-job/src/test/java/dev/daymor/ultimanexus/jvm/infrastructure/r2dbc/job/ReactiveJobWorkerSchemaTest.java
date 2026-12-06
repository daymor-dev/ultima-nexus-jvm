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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;

import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.context.ContextView;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.DirectoryTenantRuns;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.timeout;

/**
 * Unit tests for a {@link ReactiveJobWorker} of an application whose tenants each keep a queue in a schema of their
 * own: a poll covers every queue, and each outcome is recorded in the queue the job came from.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveJobWorkerSchemaTest {

    /** The instant the worker's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The declared kind. */
    private static final String KIND = "track.transcode";

    /** The per-attempt deadline of the kind. */
    private static final Duration DEADLINE = Duration.ofSeconds(5);

    /** How long a test waits for an attempt running on its own thread. */
    private static final long WAIT_MILLIS = 5_000L;

    /** The first tenant. */
    private static final String ACME = "acme";

    /** The second tenant. */
    private static final String GLOBEX = "globex";

    /** What a context naming no tenant reads as. */
    private static final String NONE = "none";

    /** Settings that never poll on their own, so each test drives the polls. */
    private static final JobWorkerSettings SETTINGS = new JobWorkerSettings(Duration.ofHours(1), Duration.ofHours(1),
        Duration.ofMinutes(1), Duration.ofDays(7), Duration.ofSeconds(5));

    /** The thread-confined tenant seam. */
    private final ThreadTenantContext tenantContext = new ThreadTenantContext();

    /** The tenant in the context of each claim, in order. */
    private final List<String> claimedAs = new CopyOnWriteArrayList<>();

    /** The tenant in the context of each recorded outcome. */
    private final List<String> recordedAs = new CopyOnWriteArrayList<>();

    /** The store the worker records through. */
    @Mock
    private ReactiveJobStorePort store;

    /** The worker a test started, stopped after it. */
    private @Nullable ReactiveJobWorker started;

    @BeforeEach
    void givenAnEmptyQueue() {

        given(store.purgeFinished(any())).willReturn(StoreAnswers.noRows());
        given(store.supersedeWaiting(NOW)).willReturn(StoreAnswers.noRows());
        given(store.recoverExpired(eq(KIND), anyInt(), eq(NOW))).willReturn(StoreAnswers.noJobs());
    }

    @AfterEach
    void tearDown() {

        if (started != null) {

            started.stop();
        }
    }

    @Test
    void shouldPollTheDefaultQueueAndThenTheQueueOfEachTenant() {

        given(store.claim(eq(KIND), anyInt(), any(), any())).willAnswer(call -> claims(null));

        worker(true).poll().block();

        assertThat(claimedAs).containsExactly(NONE, ACME, GLOBEX);
    }

    @Test
    void shouldPollOneQueueWhenNoTenantKeepsItsOwn() {

        given(store.claim(eq(KIND), anyInt(), any(), any())).willAnswer(call -> claims(null));

        worker(false).poll().block();

        assertThat(claimedAs).containsExactly(NONE);
    }

    @Test
    void shouldRecordTheOutcomeInTheQueueOfTheJobsTenant() {

        final JobClaim claim = new JobClaim(
            new Job("job-1", JobRequest.of(KIND, "t-1", "f-1").underTenant(ACME), JobState.RUNNING, 1, null, NOW, NOW),
            "token-1");
        given(store.claim(eq(KIND), anyInt(), any(), any())).willAnswer(call -> claims(claim));
        given(store.complete(claim, NOW)).willAnswer(call -> {

            return ReactorFlow.toFlow(Mono.deferContextual(view -> {

                recordedAs.add(tenantOf(view));
                return Mono.just(true);
            }));
        });

        worker(true).poll().block();

        then(store).should(timeout(WAIT_MILLIS)).complete(claim, NOW);
        assertThat(recordedAs).containsExactly(ACME);
    }

    // The claim of one queue, offered only when that queue is the job's tenant's.
    private Flow.Publisher<JobClaim> claims(final @Nullable JobClaim offered) {

        return ReactorFlow.toFlow(Flux.deferContextual(view -> {

            final String queue = tenantOf(view);
            claimedAs.add(queue);

            if (offered != null && ACME.equals(queue)) {

                return Flux.just(offered);
            }
            return Flux.<JobClaim>empty();
        }));
    }

    private static String tenantOf(final ContextView view) {

        return view.<String>getOrEmpty(TenantPropagation.CONTEXT_KEY).orElse(NONE);
    }

    private ReactiveJobWorker worker(final boolean perTenantQueues) {

        final @Nullable TenantRuns runs;

        if (perTenantQueues) {

            runs = new DirectoryTenantRuns(() -> List.of(ACME, GLOBEX), tenantContext);
        } else {

            runs = null;
        }
        final ReactiveJobWorker worker = new ReactiveJobWorker(store, List.of(new Quiet()), SETTINGS,
            StoreAnswers.fixedAt(NOW), ObservationRegistry.NOOP, JobTenants.of(tenantContext), runs);
        worker.start();
        started = worker;
        return worker;
    }

    /** A handler of the test kind that does nothing. */
    private static final class Quiet implements ReactiveJobHandler {

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(DEADLINE);
        }

        @Override
        public Flow.Publisher<Void> handle(final Job job) {

            return ReactorFlow.toFlow(Mono.<Void>empty());
        }
    }
}
