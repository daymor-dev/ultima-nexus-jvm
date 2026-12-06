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

package dev.daymor.ultimanexus.jvm.infrastructure.event.outbox;

/**
 * The idempotent statement creating the {@code un_event_outbox} table the outbox publisher writes and the relay
 * drains.
 *
 * <p>
 * An application whose annotation processor is told to include the table in the generated migration
 * ({@code -Aultimanexus.migration.frameworkTables=event-outbox}) never copies it; the statement stays reachable as
 * text for an application that provisions its schema some other way.
 * </p>
 *
 * {@snippet :
 *
 * String ddl = OutboxSchema.createTableSql();
 * }
 *
 * @author Malcolm Rozé
 * @see    OutboxSchemaInitializer
 * @since  0.9.0
 */
public final class OutboxSchema {

    /** Creates the outbox table when it is missing. */
    private static final String CREATE_TABLE_SQL = "CREATE TABLE IF NOT EXISTS un_event_outbox ("
        + "id VARCHAR(36) PRIMARY KEY, "
        + "event_type VARCHAR(32) NOT NULL, "
        + "entity_type VARCHAR(255) NOT NULL, "
        + "entity_id VARCHAR(255) NOT NULL, "
        + "payload TEXT NOT NULL, "
        + "occurred_at TIMESTAMP WITH TIME ZONE NOT NULL, "
        + "processed_at TIMESTAMP WITH TIME ZONE, "
        + "attempts INTEGER NOT NULL DEFAULT 0)";

    private OutboxSchema() {

        // Not instantiable
    }

    /**
     * The statement creating the outbox table.
     *
     * @return the statement, without a terminator, safe to run again.
     */
    public static String createTableSql() {

        return CREATE_TABLE_SQL;
    }
}
