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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinitions;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link DefaultReactiveJobQueue}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class DefaultReactiveJobQueueTest {

    /** The instant the queue's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The declared kind. */
    private static final String KIND = "track.transcode";

    /** The job's identifier. */
    private static final String JOB_ID = "job-1";

    /** The subject of the jobs. */
    private static final String TRACK = "track-1";

    /** The request every test enqueues. */
    private static final JobRequest REQUEST = JobRequest.of(KIND, TRACK, "file-1");

    /** The job the store answers with. */
    private static final Job JOB = new Job(JOB_ID, REQUEST, JobState.PENDING, 0, null, NOW, NOW);

    /** The tenant the producer's pipeline carries. */
    private static final String ACME = "acme";

    /** The tenant the subscribing thread happens to hold. */
    private static final String GLOBEX = "globex";

    /** The thread-confined tenant seam. */
    private final ThreadTenantContext tenantContext = new ThreadTenantContext();

    /** The store the queue records through. */
    @Mock
    private ReactiveJobStorePort store;

    /** The queue under test. */
    private DefaultReactiveJobQueue queue;

    @BeforeEach
    void setUp() {

        queue = new DefaultReactiveJobQueue(store,
            JobDefinitions.byKind(List.of(JobDefinition.of(KIND).withKeyPolicy(JobKeyPolicy.REPLACE))),
            Clock.fixed(NOW, ZoneOffset.UTC), JobTenants.of(tenantContext));
    }

    @AfterEach
    void tearDown() {

        tenantContext.clear();
    }

    @Test
    void shouldRecordTheJobUnderTheTenantThePipelineCarriesOverTheThreads() {

        final JobRequest owned = REQUEST.underTenant(ACME);
        final Job recorded = new Job(JOB_ID, owned, JobState.PENDING, 0, null, NOW, NOW);
        given(store.enqueue(owned, JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW))
            .willReturn(ReactorFlow.toFlow(Mono.just(recorded)));
        tenantContext.set(GLOBEX);

        StepVerifier
            .create(ReactorFlow.toMono(queue.enqueue(REQUEST)).contextWrite(DefaultReactiveJobQueueTest::carryingAcme))
            .expectNext(recorded)
            .verifyComplete();
    }

    @Test
    void shouldRecordTheJobUnderTheSubscribingThreadsTenantWhenThePipelineCarriesNone() {

        final JobRequest owned = REQUEST.underTenant(GLOBEX);
        final Job recorded = new Job(JOB_ID, owned, JobState.PENDING, 0, null, NOW, NOW);
        given(store.enqueue(owned, JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW))
            .willReturn(ReactorFlow.toFlow(Mono.just(recorded)));
        tenantContext.set(GLOBEX);

        StepVerifier.create(ReactorFlow.toMono(queue.enqueue(REQUEST))).expectNext(recorded).verifyComplete();
    }

    @Test
    void shouldSignalTheRefusalWhenTheRequestNamesAnotherTenant() {

        StepVerifier.create(ReactorFlow.toMono(queue.enqueue(REQUEST.underTenant(GLOBEX)))
            .contextWrite(DefaultReactiveJobQueueTest::carryingAcme)).verifyError(IllegalArgumentException.class);
        then(store).shouldHaveNoInteractions();
    }

    @Test
    void shouldReadOnlyTheJobsOfTheTenantThePipelineCarries() {

        given(store.find(ACME, JOB_ID)).willReturn(ReactorFlow.toFlow(Mono.empty()));
        given(store.findByKey(ACME, KIND, TRACK)).willReturn(ReactorFlow.toFlow(Flux.empty()));
        given(store.findLatestByKeys(ACME, KIND, List.of(TRACK))).willReturn(ReactorFlow.toFlow(Flux.empty()));

        StepVerifier
            .create(ReactorFlow.toMono(queue.find(JOB_ID)).contextWrite(DefaultReactiveJobQueueTest::carryingAcme))
            .verifyComplete();
        StepVerifier
            .create(ReactorFlow.toFlux(queue.jobs(KIND, TRACK)).contextWrite(DefaultReactiveJobQueueTest::carryingAcme))
            .verifyComplete();
        StepVerifier.create(ReactorFlow.toFlux(queue.latest(KIND, List.of(TRACK)))
            .contextWrite(DefaultReactiveJobQueueTest::carryingAcme)).verifyComplete();
    }

    private static Context carryingAcme(final Context context) {

        return context.put(TenantPropagation.CONTEXT_KEY, ACME);
    }

    @Test
    void shouldRecordTheJobUnderItsKindsKeyPolicyWhenEnqueuing() {

        given(store.enqueue(REQUEST, JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW))
            .willReturn(ReactorFlow.toFlow(Mono.just(JOB)));

        StepVerifier.create(ReactorFlow.toMono(queue.enqueue(REQUEST))).expectNext(JOB).verifyComplete();
    }

    @Test
    void shouldSignalTheRefusalWhenNoHandlerDeclaresTheKind() {

        StepVerifier.create(ReactorFlow.toMono(queue.enqueue(JobRequest.of("mail.send", JOB_ID, ""))))
            .verifyError(IllegalArgumentException.class);
    }

    @Test
    void shouldRequeueTheFailedJobNowWhenRetrying() {

        given(store.retryFailed(null, JOB_ID, NOW)).willReturn(ReactorFlow.toFlow(Mono.just(JOB)));

        StepVerifier.create(ReactorFlow.toMono(queue.retry(JOB_ID))).expectNext(JOB).verifyComplete();
    }

    @Test
    void shouldWithdrawTheWaitingJobNowWhenCancelling() {

        given(store.cancel(null, JOB_ID, NOW)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        StepVerifier.create(ReactorFlow.toMono(queue.cancel(JOB_ID))).verifyComplete();
    }
}
