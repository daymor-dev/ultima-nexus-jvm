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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Flow;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionRecord;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link R2dbcTransitionHistoryPort} against an in-memory R2DBC database: the row is written
 * with every field, and — the point of the port — it joins the transaction it is subscribed in, so a
 * rolled-back transition leaves no history row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcTransitionHistoryPortTest {

    /** The entity type under test. */
    private static final String ENTITY_TYPE = "Order";

    /** The source state under test. */
    private static final String DRAFT = "DRAFT";

    /** The target state under test. */
    private static final String SUBMITTED = "SUBMITTED";

    /** The event under test. */
    private static final String SUBMIT = "submit";

    /** The actor under test. */
    private static final String ALICE = "alice";

    /** The actor column as the database reports it. */
    private static final String ACTOR_COLUMN = "ACTOR";

    /** The count of history rows. */
    private static final String COUNT_SQL = "SELECT COUNT(*) FROM transition_history";

    /** The R2DBC client over a fresh in-memory database. */
    private DatabaseClient client;

    /** Runs a pipeline in one transaction on the same connection factory. */
    private TransactionalOperator transaction;

    /** The port under test. */
    private R2dbcTransitionHistoryPort port;

    @BeforeEach
    void createSchema() {

        final ConnectionFactory factory
            = ConnectionFactories.get("r2dbc:h2:mem:///history" + UUID.randomUUID() + "?options=DB_CLOSE_DELAY=-1");
        client = DatabaseClient.create(factory);
        transaction = TransactionalOperator.create(new R2dbcTransactionManager(factory));
        port = new R2dbcTransitionHistoryPort(client);

        for (final String statement: TransitionHistorySchema.statements()) {

            client.sql(statement).then().block();
        }
    }

    @Test
    void shouldAppendTheAuditRowWithEveryField() {

        // Arrange
        final UUID entityId = UUID.randomUUID();
        final TransitionRecord record = new TransitionRecord(ENTITY_TYPE, entityId, DRAFT, SUBMITTED, SUBMIT,
            Instant.parse("2026-06-29T10:15:30Z"), ALICE);

        // Act
        ReactorFlow.toMono(port.record(record)).block();

        // Assert
        assertThat(
            client.sql("SELECT entity_type, entity_id, from_state, to_state, event, actor FROM transition_history")
                .fetch()
                .one()
                .block())
            .containsEntry("ENTITY_TYPE", ENTITY_TYPE)
            .containsEntry("ENTITY_ID", entityId.toString())
            .containsEntry("FROM_STATE", DRAFT)
            .containsEntry("TO_STATE", SUBMITTED)
            .containsEntry("EVENT", SUBMIT)
            .containsEntry(ACTOR_COLUMN, ALICE);
    }

    @Test
    void shouldStoreAnAbsentActorAsNull() {

        // Arrange
        final TransitionRecord record
            = new TransitionRecord(ENTITY_TYPE, UUID.randomUUID(), DRAFT, "CANCELLED", "cancel", Instant.now(), null);

        // Act
        ReactorFlow.toMono(port.record(record)).block();

        // Assert
        assertThat(client.sql("SELECT actor FROM transition_history").fetch().one().block()).containsEntry(ACTOR_COLUMN,
            null);
    }

    @Test
    void shouldLeaveNoRowWhenTheSurroundingTransactionRollsBack() {

        // Arrange
        final TransitionRecord record
            = new TransitionRecord(ENTITY_TYPE, UUID.randomUUID(), DRAFT, SUBMITTED, SUBMIT, Instant.now(), "bob");
        final Flow.Publisher<Void> written = port.record(record);

        // Act: the row is written, then the transition fails
        ReactorFlow.toMono(written)
            .then(Mono.<Void>error(new IllegalStateException("transition failed")))
            .as(transaction::transactional)
            .onErrorResume(IllegalStateException.class, error -> Mono.empty())
            .block();

        // Assert
        assertThat(count()).isZero();
    }

    @Test
    void shouldKeepTheRowWhenTheSurroundingTransactionCommits() {

        // Arrange
        final TransitionRecord record
            = new TransitionRecord(ENTITY_TYPE, UUID.randomUUID(), DRAFT, SUBMITTED, SUBMIT, Instant.now(), "bob");

        // Act
        ReactorFlow.toMono(port.record(record)).as(transaction::transactional).block();

        // Assert
        assertThat(count()).isEqualTo(1L);
    }

    private Long count() {

        return client.sql(COUNT_SQL).map(row -> row.get(0, Long.class)).one().block();
    }
}
