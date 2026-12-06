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

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.Flow;

import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.ReactiveTransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionRecord;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * R2DBC {@link ReactiveTransitionHistoryPort}: appends one row to the shared
 * {@code transition_history} table through a {@link DatabaseClient}.
 *
 * <p>
 * The statement runs on the connection the subscribing pipeline already holds, so
 * inside a generated transition's transaction it is part of that transaction: the
 * row commits with the state change, and a rolled-back transition leaves none. The
 * schema is the one the blocking {@link JdbcTransitionHistoryPort} writes, which the
 * application owns.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveTransitionHistoryPort port = new R2dbcTransitionHistoryPort(databaseClient);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcTransitionHistoryPort
 * @since  0.9.0
 */
public final class R2dbcTransitionHistoryPort implements ReactiveTransitionHistoryPort {

    /** The insert statement, with one named bind per column. */
    private static final String INSERT_SQL
        = "INSERT INTO transition_history (entity_type, entity_id, from_state, to_state, event, occurred_at, actor) "
            + "VALUES (:entityType, :entityId, :fromState, :toState, :event, :occurredAt, :actor)";

    /** The bind name of the acting principal. */
    private static final String ACTOR = "actor";

    /** The R2DBC client the rows are written through. */
    private final DatabaseClient databaseClient;

    /**
     * Creates the port over the application's R2DBC client.
     *
     * @param client the R2DBC client.
     */
    public R2dbcTransitionHistoryPort(final DatabaseClient client) {

        this.databaseClient = client;
    }

    @Override
    public Flow.Publisher<Void> record(final TransitionRecord record) {

        DatabaseClient.GenericExecuteSpec statement = databaseClient.sql(INSERT_SQL)
            .bind("entityType", record.entityType())
            .bind("entityId", String.valueOf(record.entityId()))
            .bind("fromState", record.fromState())
            .bind("toState", record.toState())
            .bind("event", record.event())
            .bind("occurredAt", LocalDateTime.ofInstant(record.occurredAt(), ZoneOffset.UTC));

        if (record.actor() == null) {

            statement = statement.bindNull(ACTOR, String.class);
        } else {

            statement = statement.bind(ACTOR, record.actor());
        }
        return ReactorFlow.toFlow(statement.fetch().rowsUpdated().then());
    }
}
