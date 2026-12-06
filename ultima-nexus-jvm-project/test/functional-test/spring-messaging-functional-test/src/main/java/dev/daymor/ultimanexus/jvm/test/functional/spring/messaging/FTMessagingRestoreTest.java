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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Verifies the message-driven soft-delete restore: a delete then a restore
 * command round-trips a soft-deletable row out of and back into visibility.
 *
 * <p>
 * The framework generates a {@code {prefix}Restore} consumer when a
 * soft-deletable {@code @ExposeMessaging} entity is {@code restorable}. The suite
 * seeds a row, soft-deletes it — the row leaves the default-visible view — then
 * restores it by id and asserts it is visible again.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTMessagingWriteTest
 * @since  0.9.0
 */
public interface FTMessagingRestoreTest extends FTMessagingWriteTest {

    /** The restore consumer operation suffix. */
    String RESTORE = "Restore";

    /**
     * Returns the SQL predicate over the entity's table that counts only the rows
     * a default read would see — {@code "deleted = false"} for the framework's
     * soft-delete flag column, or a variant the entity's mapping requires.
     *
     * @return the visible-row SQL predicate
     */
    default String getVisibleRowPredicate() {

        return "deleted = false";
    }

    /**
     * Counts the rows still visible after a delete, honouring the soft-delete
     * marker: a soft-deleted row stays in the table, so the write suite's delete
     * assertion must count only the visible ones rather than every row.
     *
     * @return the count of rows still visible to a default read
     */
    @Override
    default long remainingRowCount() {

        return visibleRowCount();
    }

    /**
     * Sends a save, a delete then a restore command and awaits the row's return.
     */
    @Test
    @DisplayName("A restore message returns a soft-deleted row to visibility")
    default void shouldRestoreRowWhenRestoreMessageReceived() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());
        await().atMost(MESSAGING_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as(SEEDED_ID).isNotNull());

        final String id = firstId();
        sendMessage(EventType.DELETED, DELETE, id, "");
        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(visibleRowCount()).as("visible after delete").isZero());

        sendMessage(EventType.CREATED, RESTORE, id, "");
        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(visibleRowCount()).as("visible after restore").isEqualTo(1L));
        Assertions.assertTrue(visibleRowCount() == 1L, "the restore message should return the row to visibility");
    }

    /**
     * Counts the rows a default read would see, honouring the soft-delete flag.
     *
     * @return the visible row count
     */
    default long visibleRowCount() {

        final Long count = jdbc().queryForObject(
            "SELECT count(*) FROM " + getTableName() + " WHERE " + getVisibleRowPredicate(), Long.class);

        if (count == null) {

            return 0L;
        }
        return count;
    }
}
