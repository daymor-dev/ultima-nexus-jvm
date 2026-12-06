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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;

/**
 * The live PostgreSQL database every relational job-store integration test
 * runs against, and the values those tests share.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JdbcJobStoreFixture {

    /** The kind every job belongs to. */
    static final String KIND = "report.render";

    /** The subject most jobs are about. */
    static final String KEY = "report-1";

    /** The instant every transition starts from, truncated to what a timestamp column keeps. */
    static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    /** How long a claim lasts. */
    static final Duration LEASE = Duration.ofMinutes(11);

    /** The reason every failed attempt records. */
    static final String BROKEN = "renderer unavailable";

    /** The payload of the older of two jobs. */
    static final String FIRST = "first";

    /** The payload of the newer of two jobs. */
    static final String SECOND = "second";

    /** An empty payload. */
    static final String EMPTY_JSON = "{}";

    /** The PostgreSQL container the store runs on. */
    private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:alpine");

    /** The statistics over the last provisioned table. */
    private @Nullable JdbcJobStats provisioned;

    /**
     * Starts the database.
     */
    void start() {

        postgres.start();
    }

    /**
     * Stops the database.
     */
    void stop() {

        postgres.stop();
    }

    /**
     * Provisions the table, empties it, and returns a store over it.
     *
     * @return a store over the empty queue.
     */
    DriverManagerDataSource dataSource() {

        return new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }

    JdbcJobStore emptyStore() {

        final DriverManagerDataSource dataSource = dataSource();
        new JobSchemaInitializer(dataSource).afterSingletonsInstantiated();
        final JdbcClient client = JdbcClient.create(dataSource);
        client.sql("DELETE FROM background_job").update();
        provisioned = new JdbcJobStats(client);
        return new JdbcJobStore(client);
    }

    /**
     * Returns the statistics over the table {@link #emptyStore()} provisioned.
     *
     * @return the statistics.
     */
    JdbcJobStats statistics() {

        return Objects.requireNonNull(provisioned, "emptyStore() must run first");
    }

    /**
     * Enqueues one job and claims it.
     *
     * @param  jobStore the store to enqueue in.
     * @return          the claim.
     */
    static JobClaim enqueueAndClaim(final JdbcJobStore jobStore) {

        jobStore.enqueue(JobRequest.of(KIND, KEY, EMPTY_JSON), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW);
        return jobStore.claim(KIND, 1, NOW, NOW.plus(LEASE)).getFirst();
    }
}
