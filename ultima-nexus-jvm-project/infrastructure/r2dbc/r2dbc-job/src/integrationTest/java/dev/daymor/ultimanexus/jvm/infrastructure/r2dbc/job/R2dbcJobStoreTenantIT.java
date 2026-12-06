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

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.Flow;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving the reactive job store keeps each tenant's keys, dedupe keys, replacement,
 * reads, retries and cancels to that tenant, against a real PostgreSQL database over R2DBC.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcJobStoreTenantIT {

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** The kind every job belongs to. */
    private static final String KIND = "track.transcode";

    /** The subject most jobs are about. */
    private static final String KEY = "track-1";

    /** The payload of the older of two jobs. */
    private static final String FIRST = "file-1";

    /** The payload of the newer of two jobs. */
    private static final String SECOND = "file-2";

    /** The instant every transition starts from, truncated to what a timestamp column keeps. */
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    /** How long a claim lasts. */
    private static final Duration LEASE = Duration.ofMinutes(22);

    /** How long a blocking read of a publisher may take. */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    /** A tenant enqueuing jobs. */
    private static final String ACME = "acme";

    /** Another tenant using the same kinds, keys and dedupe keys. */
    private static final String GLOBEX = "globex";

    /** The store under test, over the live container. */
    private R2dbcJobStore store;

    @BeforeAll
    static void startContainer() {

        POSTGRES.start();
    }

    @AfterAll
    static void stopContainer() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        final ConnectionFactory connectionFactory = ConnectionFactories.get("r2dbc:postgresql://"
            + POSTGRES.getUsername()
            + ":"
            + POSTGRES.getPassword()
            + "@"
            + POSTGRES.getHost()
            + ":"
            + POSTGRES.getFirstMappedPort()
            + "/"
            + POSTGRES.getDatabaseName());
        new ReactiveJobSchemaInitializer(connectionFactory).afterSingletonsInstantiated();
        final DatabaseClient client = DatabaseClient.create(connectionFactory);
        client.sql("DELETE FROM background_job").fetch().rowsUpdated().block(READ_TIMEOUT);
        store = new R2dbcJobStore(client);
    }

    @Test
    void shouldKeepEachTenantsDedupeKeysReplacementAndReadsToThatTenant() {

        final JobRequest acmeRequest = JobRequest.of(KIND, KEY, FIRST).underTenant(ACME).withDedupeKey(FIRST);
        final JobRequest globexRequest = JobRequest.of(KIND, KEY, SECOND).underTenant(GLOBEX).withDedupeKey(FIRST);

        final Job acme = one(store.enqueue(acmeRequest, JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW));
        final Job globex = one(store.enqueue(globexRequest, JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW));
        one(store.supersedeWaiting(NOW));

        assertThat(globex.id()).as("the same dedupe key from another tenant").isNotEqualTo(acme.id());
        assertThat(globex.tenant()).isEqualTo(GLOBEX);
        assertThat(one(store.find(ACME, acme.id())).state()).as("another tenant's newer job replaces nothing")
            .isEqualTo(JobState.PENDING);
        assertThat(all(store.find(GLOBEX, acme.id()))).isEmpty();
        assertThat(all(store.find(null, acme.id()))).isEmpty();
        assertThat(all(store.findByKey(GLOBEX, KIND, KEY))).extracting(Job::id).containsExactly(globex.id());
        assertThat(all(store.findLatestByKeys(ACME, KIND, List.of(KEY)))).extracting(Job::id)
            .containsExactly(acme.id());
        assertThat(all(store.cancel(GLOBEX, acme.id(), NOW))).isEmpty();
        assertThat(all(store.retryFailed(GLOBEX, acme.id(), NOW))).isEmpty();
    }

    @Test
    void shouldClaimEachTenantsJobForTheSameKeyWithItsTenant() {

        one(store.enqueue(JobRequest.of(KIND, KEY, FIRST).underTenant(ACME), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS,
            NOW));
        one(store.enqueue(JobRequest.of(KIND, KEY, SECOND).underTenant(GLOBEX), JobKeyPolicy.QUEUE,
            JobDedupeScope.ALWAYS, NOW));

        assertThat(all(store.claim(KIND, 2, NOW, NOW.plus(LEASE)))).extracting(claim -> claim.job().tenant())
            .containsExactlyInAnyOrder(ACME, GLOBEX);
    }

    private static <T> T one(final Flow.Publisher<T> publisher) {

        return Mono.from(ReactorFlow.toFlux(publisher)).blockOptional(READ_TIMEOUT).orElseThrow();
    }

    private static <T> List<T> all(final Flow.Publisher<T> publisher) {

        return Flux.from(ReactorFlow.toFlux(publisher)).collectList().blockOptional(READ_TIMEOUT).orElseThrow();
    }
}
