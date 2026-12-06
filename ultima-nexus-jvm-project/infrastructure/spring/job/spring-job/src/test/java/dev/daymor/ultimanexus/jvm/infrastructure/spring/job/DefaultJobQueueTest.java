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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinitions;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link DefaultJobQueue}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class DefaultJobQueueTest {

    /** The instant the queue's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The declared kind. */
    private static final String KIND = "track.transcode";

    /** The subject the jobs are about. */
    private static final String KEY = "track-1";

    /** A kind no handler declares. */
    private static final String UNDECLARED = "mail.send";

    /** The job's identifier. */
    private static final String JOB_ID = "job-1";

    /** The request every test enqueues. */
    private static final JobRequest REQUEST = JobRequest.of(KIND, KEY, "file-1");

    /** The job the store answers with. */
    private static final Job JOB = new Job(JOB_ID, REQUEST, JobState.PENDING, 0, null, NOW, NOW);

    /** The tenant the producer is bound to. */
    private static final String ACME = "acme";

    /** The tenant seam the producer is bound through. */
    private final ThreadTenantContext tenantContext = new ThreadTenantContext();

    /** The store the queue records through. */
    @Mock
    private JobStorePort store;

    /** The queue under test. */
    private DefaultJobQueue queue;

    @BeforeEach
    void setUp() {

        queue = new DefaultJobQueue(store,
            JobDefinitions.byKind(List.of(JobDefinition.of(KIND).withKeyPolicy(JobKeyPolicy.REPLACE))),
            Clock.fixed(NOW, ZoneOffset.UTC), JobTenants.of(tenantContext));
    }

    @AfterEach
    void tearDown() {

        tenantContext.clear();
    }

    @Test
    void shouldRecordTheJobUnderTheProducersTenantWhenOneIsBound() {

        final JobRequest owned = REQUEST.underTenant(ACME);
        final Job recorded = new Job(JOB_ID, owned, JobState.PENDING, 0, null, NOW, NOW);
        given(store.enqueue(owned, JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW)).willReturn(recorded);
        tenantContext.set(ACME);

        assertThat(queue.enqueue(REQUEST).tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldRefuseRequestNamingAnotherTenantThanTheProducers() {

        tenantContext.set(ACME);
        final JobRequest foreign = REQUEST.underTenant("globex");

        assertThatThrownBy(() -> queue.enqueue(foreign)).isInstanceOf(IllegalArgumentException.class);
        then(store).shouldHaveNoInteractions();
    }

    @Test
    void shouldReadRetryAndCancelOnlyTheCallersTenantsJobsWhenOneIsBound() {

        given(store.find(ACME, JOB_ID)).willReturn(Optional.empty());
        given(store.retryFailed(ACME, JOB_ID, NOW)).willReturn(Optional.empty());
        given(store.cancel(ACME, JOB_ID, NOW)).willReturn(Optional.empty());
        given(store.findByKey(ACME, KIND, KEY)).willReturn(List.of());
        tenantContext.set(ACME);

        assertThat(queue.find(JOB_ID)).isEmpty();
        assertThat(queue.retry(JOB_ID)).isEmpty();
        assertThat(queue.cancel(JOB_ID)).isEmpty();
        assertThat(queue.jobs(KIND, KEY)).isEmpty();
    }

    @Test
    void shouldRecordTheJobUnderItsKindsKeyPolicyWhenEnqueuing() {

        given(store.enqueue(REQUEST, JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW)).willReturn(JOB);

        assertThat(queue.enqueue(REQUEST)).isEqualTo(JOB);
    }

    @Test
    void shouldRefuseTheRequestWhenNoHandlerDeclaresItsKind() {

        final JobRequest unknown = JobRequest.of(UNDECLARED, KEY, "");

        assertThatThrownBy(() -> queue.enqueue(unknown)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(UNDECLARED);
    }

    @Test
    void shouldListTheKeysJobsWhenAsked() {

        given(store.findByKey(null, KIND, KEY)).willReturn(List.of(JOB));

        assertThat(queue.jobs(KIND, KEY)).containsExactly(JOB);
    }

    @Test
    void shouldKeyTheNewestJobsByTheirSubjectWhenAskedForSeveral() {

        given(store.findLatestByKeys(null, KIND, List.of(KEY))).willReturn(List.of(JOB));

        assertThat(queue.latest(KIND, List.of(KEY))).containsExactly(entry(KEY, JOB));
    }

    @Test
    void shouldRequeueTheFailedJobNowWhenRetrying() {

        given(store.retryFailed(null, JOB_ID, NOW)).willReturn(Optional.of(JOB));

        assertThat(queue.retry(JOB_ID)).contains(JOB);
    }

    @Test
    void shouldWithdrawTheWaitingJobNowWhenCancelling() {

        given(store.cancel(null, JOB_ID, NOW)).willReturn(Optional.empty());

        assertThat(queue.cancel(JOB_ID)).isEmpty();
    }

    @Test
    void shouldReadTheJobWhenFindingIt() {

        given(store.find(null, JOB_ID)).willReturn(Optional.of(JOB));

        assertThat(queue.find(JOB_ID)).contains(JOB);
    }
}
