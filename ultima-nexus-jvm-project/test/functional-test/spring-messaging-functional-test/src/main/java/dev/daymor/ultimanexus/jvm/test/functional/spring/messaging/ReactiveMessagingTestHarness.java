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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.r2dbc.core.DatabaseClient;

/**
 * The template hooks a reactive message-driven functional test supplies, and the shared mechanics the reactive
 * messaging suites drive through them - the R2DBC peer of {@link MessagingTestHarness}.
 *
 * <p>
 * A reactive application has no JDBC {@code DataSource}, so the row assertions run through the application's own
 * {@link DatabaseClient}. Every query blocks the test thread, never an event-loop thread: a test method is not a
 * reactive context.
 * </p>
 *
 * {@snippet :
 * class TelemetryMessagingFT implements FTReactiveMessagingWriteTest {
 *
 *     @Autowired
 *     private DatabaseClient databaseClient;
 *
 *     @Override
 *     public DatabaseClient getDatabaseClient() {
 *
 *         return databaseClient;
 *     }
 *
 *     @Override
 *     public String getTableName() {
 *
 *         return "telemetry";
 *     }
 *
 *     // ... the MessagingCommandHarness accessors and getUpdatePayload(String)
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingTestHarness
 * @since  0.9.0
 */
public interface ReactiveMessagingTestHarness extends MessagingCommandHarness {

    /** SQL prefix counting the rows of the entity's table. */
    String SELECT_COUNT_FROM = "SELECT count(*) FROM ";

    /** SQL prefix selecting the id column from the entity's table. */
    String SELECT_ID_FROM = "SELECT CAST(id AS VARCHAR) FROM ";

    /**
     * Returns the reactive client the persisted write is asserted against.
     *
     * @return the application database client, never {@code null}
     */
    DatabaseClient getDatabaseClient();

    /**
     * Returns the snake-case table the entity persists to, asserted against directly because a message-driven entity
     * exposes no read endpoint.
     *
     * @return the entity's table name
     */
    String getTableName();

    /**
     * Empties the entity's table before each test so one command's rows do not leak into the next assertion.
     */
    @BeforeEach
    default void clearTable() {

        getDatabaseClient().sql("TRUNCATE TABLE " + getTableName() + " CASCADE").fetch().rowsUpdated().block();
    }

    /**
     * Counts every row in the entity's table.
     *
     * @return the current row count
     */
    default long rowCount() {

        final Long count
            = getDatabaseClient().sql(SELECT_COUNT_FROM + getTableName()).mapValue(Long.class).first().block();

        if (count == null) {

            return 0L;
        }
        return count;
    }

    /**
     * Returns the SQL predicate over the entity's table that matches only the rows a default read would see:
     * {@code "deleted = false"} for the framework's soft-delete flag column.
     *
     * @return the visible-row SQL predicate
     */
    default String getVisibleRowPredicate() {

        return "deleted = false";
    }

    /**
     * Counts the rows a default read would see, honouring the soft-delete flag.
     *
     * @return the visible row count
     */
    default long visibleRowCount() {

        final Long count
            = getDatabaseClient().sql(SELECT_COUNT_FROM + getTableName() + " WHERE " + getVisibleRowPredicate())
                .mapValue(Long.class)
                .first()
                .block();

        if (count == null) {

            return 0L;
        }
        return count;
    }

    /**
     * Counts the rows still visible after a delete. A soft-deleting entity keeps the row with its delete marker set,
     * so its generated test overrides this to count only the visible rows; any other entity removes the row, and
     * every row counts.
     *
     * @return the count of rows still visible to a default read
     */
    default long remainingRowCount() {

        return rowCount();
    }

    /**
     * Returns the id of the first persisted row, or {@code null} when the table is empty.
     *
     * @return the persisted row's id as text, or {@code null}
     */
    default @Nullable String firstId() {

        return getDatabaseClient().sql(SELECT_ID_FROM + getTableName() + " LIMIT 1")
            .mapValue(String.class)
            .first()
            .block();
    }

    /**
     * Returns the ids of every persisted row, as text.
     *
     * @return the persisted rows' ids
     */
    default List<String> allIds() {

        return getDatabaseClient().sql(SELECT_ID_FROM + getTableName())
            .mapValue(String.class)
            .all()
            .collectList()
            .blockOptional()
            .orElse(List.of());
    }

    /**
     * Returns the persisted row with the given id as JSON text, so a suite can assert a column value without knowing
     * the column's name or type.
     *
     * @param  id the row's id as text
     * @return    the row as JSON text, or an empty string when no such row exists
     */
    default String rowText(final String id) {

        final String text = getDatabaseClient()
            .sql("SELECT row_to_json(t)::text FROM " + getTableName() + " t WHERE CAST(t.id AS VARCHAR) = :id")
            .bind("id", id)
            .mapValue(String.class)
            .first()
            .block();

        if (text == null) {

            return "";
        }
        return text;
    }
}
