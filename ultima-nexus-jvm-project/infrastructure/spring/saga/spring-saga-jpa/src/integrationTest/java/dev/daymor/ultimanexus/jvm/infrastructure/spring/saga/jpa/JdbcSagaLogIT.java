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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.saga.jpa;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStatus;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStep;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStepRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.StepStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving the saga log round-trips
 * against a real PostgreSQL database.
 *
 * <p>
 * What matters here is what a unit test cannot show: that the schema
 * script runs, that the portable SQL the log is written in is accepted,
 * and above all that {@link SagaLogPort#findRunning()} returns exactly
 * the executions a restarted application would need to resume. A log
 * that stored records but could not answer that question would leave
 * every interrupted saga stranded.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcSagaLogIT {

    /** The saga the stored records belong to. */
    private static final String SAGA_NAME = "place-order";

    /** The first step's name. */
    private static final String RESERVE = "reserve-stock";

    /** The pivot step's name. */
    private static final String CHARGE = "charge-card";

    /** How many recent records the listing asks for. */
    private static final int RECENT_LIMIT = 10;

    /** How far back the older record of the ordering test started. */
    private static final int OLDER_BY_SECONDS = 60;

    /** Counts the stored executions. */
    private static final String COUNT_SAGAS = "SELECT COUNT(*) FROM saga_log";

    /** The id of the round-trip test's execution. */
    private static final String ROUND_TRIP_ID = "saga-round-trip";

    /** The failure message the round-trip test stores. */
    private static final String DECLINED = "declined";

    /** The id the replacement test saves twice. */
    private static final String REPLACE_ID = "saga-replace";

    /** The id of the still-running execution. */
    private static final String RUNNING_ID = "saga-running";

    /** The id of the unwinding execution. */
    private static final String COMPENSATING_ID = "saga-compensating";

    /** The id of the execution with no end moment. */
    private static final String OPEN_ID = "saga-open";

    /** The id of the execution that reached a terminal status. */
    private static final String CLOSED_ID = "saga-closed";

    /** The id of the earlier execution in the ordering test. */
    private static final String OLDER_ID = "saga-older";

    /** The id of the later execution in the ordering test. */
    private static final String NEWER_ID = "saga-newer";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** The definition the stored records describe. */
    private static final SagaDefinition DEFINITION
        = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, context -> context, context -> context),
            SagaStep.pivot(CHARGE, context -> context));

    /** The log under test, over the live container. */
    private SagaLogPort log;

    /** How the test inspects and clears the tables. */
    private JdbcTemplate jdbcTemplate;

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

        final DriverManagerDataSource dataSource
            = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());

        new SagaLogSchemaInitializer(dataSource).afterSingletonsInstantiated();

        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.update("DELETE FROM saga_log_step");
        jdbcTemplate.update("DELETE FROM saga_log");
        log = new JdbcSagaLog(jdbcTemplate);
    }

    /**
     * Returns a record of the shared definition under the given id.
     *
     * @param  sagaId the execution id.
     * @return        the record.
     */
    private static SagaRecord recordFor(final String sagaId) {

        return SagaRecord.starting(sagaId, DEFINITION, Instant.now());
    }

    @Test
    void shouldProvisionTheTablesSoTheFirstWriteSucceeds() {

        log.save(recordFor("saga-provision"));

        assertThat(jdbcTemplate.queryForObject(COUNT_SAGAS, Integer.class)).isEqualTo(1);
    }

    @Test
    void shouldRoundTripEveryStepOutcome() {

        final SagaRecord stored = recordFor(ROUND_TRIP_ID)
            .withStep(0, SagaStepRecord.pending(DEFINITION.stepAt(0)).withStatus(StepStatus.COMPENSATED))
            .withStep(1, SagaStepRecord.pending(DEFINITION.stepAt(1))
                .withFailure(StepStatus.FAILED, new IllegalStateException(DECLINED)));
        log.save(stored);

        final SagaRecord read = log.findById(ROUND_TRIP_ID).orElseThrow();

        assertThat(read.sagaName()).isEqualTo(SAGA_NAME);
        assertThat(read.steps()).extracting(SagaStepRecord::name).containsExactly(RESERVE, CHARGE);
        assertThat(read.steps()).extracting(SagaStepRecord::status)
            .containsExactly(StepStatus.COMPENSATED, StepStatus.FAILED);
        assertThat(read.failedStep().orElseThrow().failure()).contains(DECLINED);
    }

    @Test
    void shouldReplaceTheStoredRecordWhenTheSameSagaIsSavedAgain() {

        log.save(recordFor(REPLACE_ID));
        log.save(recordFor(REPLACE_ID).withStatus(SagaStatus.COMPLETED, Instant.now()));

        assertThat(jdbcTemplate.queryForObject(COUNT_SAGAS, Integer.class)).isEqualTo(1);
        assertThat(log.findById(REPLACE_ID).orElseThrow().status()).isEqualTo(SagaStatus.COMPLETED);
    }

    @Test
    void shouldListOnlyTheExecutionsThatHaveNotFinished() {

        log.save(recordFor(RUNNING_ID));
        log.save(recordFor(COMPENSATING_ID).withStatus(SagaStatus.COMPENSATING, Instant.now()));
        log.save(recordFor("saga-done").withStatus(SagaStatus.COMPLETED, Instant.now()));

        final List<SagaRecord> running = log.findRunning();

        assertThat(running).extracting(SagaRecord::sagaId).containsExactlyInAnyOrder(RUNNING_ID, COMPENSATING_ID);
    }

    @Test
    void shouldStampTheEndMomentOnlyOnceTheSagaIsTerminal() {

        log.save(recordFor(OPEN_ID));
        log.save(recordFor(CLOSED_ID).withStatus(SagaStatus.COMPENSATED, Instant.now()));

        assertThat(log.findById(OPEN_ID).orElseThrow().endedAtIfAny()).isEmpty();
        assertThat(log.findById(CLOSED_ID).orElseThrow().endedAtIfAny()).isPresent();
    }

    @Test
    void shouldListTheMostRecentExecutionsNewestFirst() {

        log.save(SagaRecord.starting(OLDER_ID, DEFINITION, Instant.now().minusSeconds(OLDER_BY_SECONDS)));
        log.save(SagaRecord.starting(NEWER_ID, DEFINITION, Instant.now()));

        assertThat(log.findRecent(RECENT_LIMIT)).extracting(SagaRecord::sagaId).containsExactly(NEWER_ID, OLDER_ID);
    }

    @Test
    void shouldReportNothingForTheUnknownExecution() {

        assertThat(log.findById("saga-absent")).isEmpty();
    }
}
