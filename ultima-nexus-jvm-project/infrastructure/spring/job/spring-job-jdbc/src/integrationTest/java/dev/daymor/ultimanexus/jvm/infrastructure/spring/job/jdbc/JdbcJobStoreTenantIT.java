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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving that the relational job store keeps each tenant's jobs to that tenant: its
 * keys, dedupe keys, ordering and replacement, and its reads, retries and cancels, against a real PostgreSQL database.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcJobStoreTenantIT {

    /** The tenant enqueuing first. */
    private static final String ACME = "acme";

    /** Another tenant using the same kinds, keys and dedupe keys. */
    private static final String GLOBEX = "globex";

    /** The dedupe key both tenants enqueue under. */
    private static final String DEDUPE_KEY = "file-1";

    /** How long a claim lasts. */
    private static final Duration LEASE = Duration.ofMinutes(1);

    /** The instant every transition is stamped with. */
    private static final Instant NOW = JdbcJobStoreFixture.NOW;

    /** The live database the store under test runs on. */
    private static final JdbcJobStoreFixture DATABASE = new JdbcJobStoreFixture();

    /** The store under test, emptied before each test. */
    private JdbcJobStore store;

    private static JobRequest requestOf(final String tenant) {

        return JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, tenant).underTenant(tenant);
    }

    @BeforeAll
    static void startDatabase() {

        DATABASE.start();
    }

    @AfterAll
    static void stopDatabase() {

        DATABASE.stop();
    }

    @BeforeEach
    void emptyTheQueue() {

        store = DATABASE.emptyStore();
    }

    @Test
    void shouldRecordTheTenantJobWasEnqueuedUnderAndHandItToTheClaim() {

        store.enqueue(requestOf(ACME), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW);

        final JobClaim claim = store.claim(JdbcJobStoreFixture.KIND, 1, NOW, NOW.plus(LEASE)).getFirst();

        assertThat(claim.job().tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldRecordJobOfEachTenantWhenTwoTenantsEnqueueTheSameDedupeKey() {

        final Job acme
            = store.enqueue(requestOf(ACME).withDedupeKey(DEDUPE_KEY), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW);
        final Job globex = store.enqueue(requestOf(GLOBEX).withDedupeKey(DEDUPE_KEY), JobKeyPolicy.QUEUE,
            JobDedupeScope.ALWAYS, NOW);

        assertThat(globex.id()).isNotEqualTo(acme.id());
        assertThat(globex.tenant()).isEqualTo(GLOBEX);
        assertThat(
            store.enqueue(requestOf(GLOBEX).withDedupeKey(DEDUPE_KEY), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW)
                .id())
            .as("the same tenant still collides")
            .isEqualTo(globex.id());
    }

    @Test
    void shouldReplaceOnlyTheSameTenantsWaitingJobWhenNewerOneIsEnqueuedForTheKey() {

        final Job acme = store.enqueue(requestOf(ACME), JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW);

        store.enqueue(requestOf(GLOBEX), JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW);
        store.supersedeWaiting(NOW);

        assertThat(store.find(ACME, acme.id())).get().extracting(Job::state).isEqualTo(JobState.PENDING);
    }

    @Test
    void shouldClaimEachTenantsJobForTheSameKeyWithoutWaitingOnTheOther() {

        store.enqueue(requestOf(ACME), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW);
        store.enqueue(requestOf(GLOBEX), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW);

        final List<JobClaim> claims = store.claim(JdbcJobStoreFixture.KIND, 2, NOW, NOW.plus(LEASE));

        assertThat(claims).extracting(claim -> claim.job().tenant()).containsExactlyInAnyOrder(ACME, GLOBEX);
    }

    @Test
    void shouldNeverReadRetryOrCancelAnotherTenantsJob() {

        final Job acme = store.enqueue(requestOf(ACME), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW);

        assertThat(store.find(GLOBEX, acme.id())).isEmpty();
        assertThat(store.find(null, acme.id())).as("a caller with no tenant").isEmpty();
        assertThat(store.findByKey(GLOBEX, JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY)).isEmpty();
        assertThat(store.findLatestByKeys(GLOBEX, JdbcJobStoreFixture.KIND, List.of(JdbcJobStoreFixture.KEY)))
            .isEmpty();
        assertThat(store.cancel(GLOBEX, acme.id(), NOW)).isEmpty();
        assertThat(store.find(ACME, acme.id())).get().extracting(Job::state).isEqualTo(JobState.PENDING);
        assertThat(store.findByKey(ACME, JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY)).extracting(Job::id)
            .containsExactly(acme.id());
    }

    @Test
    void shouldNeverRetryAnotherTenantsFailedJob() {

        store.enqueue(requestOf(ACME), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW);
        final JobClaim claim = store.claim(JdbcJobStoreFixture.KIND, 1, NOW, NOW.plus(LEASE)).getFirst();
        store.giveUp(claim, JdbcJobStoreFixture.BROKEN, NOW);

        assertThat(store.retryFailed(GLOBEX, claim.job().id(), NOW)).isEmpty();
        assertThat(store.retryFailed(ACME, claim.job().id(), NOW)).get()
            .extracting(Job::state)
            .isEqualTo(JobState.PENDING);
    }

    @Test
    void shouldGiveTheJobsOfAnOlderTableNoTenantWhenTheSchemaIsProvisionedAgain() {

        final DriverManagerDataSource dataSource = DATABASE.dataSource();
        final JdbcClient client = JdbcClient.create(dataSource);
        client.sql("DROP TABLE background_job").update();
        client.sql("CREATE TABLE background_job (id VARCHAR(64) NOT NULL, seq BIGINT GENERATED ALWAYS AS IDENTITY, "
            + "kind VARCHAR(200) NOT NULL, job_key VARCHAR(200) NOT NULL, dedupe_key VARCHAR(200), "
            + "key_policy VARCHAR(20) NOT NULL, payload TEXT NOT NULL, state VARCHAR(20) NOT NULL, "
            + "attempts INTEGER NOT NULL DEFAULT 0, due_at TIMESTAMP NOT NULL, claim_token VARCHAR(64), "
            + "last_error VARCHAR(2000), enqueued_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL, "
            + "CONSTRAINT pk_background_job PRIMARY KEY (id), "
            + "CONSTRAINT uq_background_job_dedupe UNIQUE (kind, dedupe_key))").update();
        client.sql("INSERT INTO background_job (id, kind, job_key, key_policy, payload, state, due_at, enqueued_at, "
            + "updated_at) VALUES ('old-1', 'report.render', 'report-1', 'QUEUE', '{}', 'PENDING', now(), now(), "
            + "now())").update();

        new JobSchemaInitializer(dataSource).afterSingletonsInstantiated();
        final JdbcJobStore upgraded = new JdbcJobStore(client);

        assertThat(upgraded.find(null, "old-1")).get().extracting(Job::tenant).isNull();
        assertThat(
            upgraded.enqueue(requestOf(ACME).withDedupeKey(DEDUPE_KEY), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW)
                .tenant())
            .isEqualTo(ACME);
        assertThat(upgraded
            .enqueue(requestOf(GLOBEX).withDedupeKey(DEDUPE_KEY), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW)
            .tenant()).isEqualTo(GLOBEX);
    }
}
