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

import java.time.Duration;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Verifies the message-driven write lifecycle: a save, an update and a delete
 * command each land in the entity's table with no HTTP request.
 *
 * <p>
 * The framework generates a {@code {prefix}Save} / {@code {prefix}Update} /
 * {@code {prefix}Delete} consumer for a {@code @ExposeMessaging} entity in place
 * of a controller. The suite feeds an {@code EventMessage} into each through the
 * test binder and asserts the row count against the real table, because the
 * entity exposes no read endpoint. The consumer processes asynchronously, so
 * every assertion awaits the write. A suite running as a tenant
 * ({@link #getMessageTenant()}) publishes every command under it, and the saved
 * row must be recorded under that tenant.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 * import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
 *
 * @SpringBootTest(properties = "spring.cloud.function.definition=dispatchSave;dispatchUpdate;dispatchDelete")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
 * })
 * class DispatchMessagingFT implements FTMessagingWriteTest {
 *     // template hooks from MessagingTestHarness
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingTestHarness
 * @since  0.9.0
 */
public interface FTMessagingWriteTest extends MessagingTestHarness {

    /** The save consumer operation suffix. */
    String SAVE = "Save";

    /** The update consumer operation suffix. */
    String UPDATE = "Update";

    /** The delete consumer operation suffix. */
    String DELETE = "Delete";

    /** Maximum wait for a consumer to process a message. */
    Duration MESSAGING_TIMEOUT = Duration.ofSeconds(15);

    /** Assertion label for the id read back after a seed. */
    String SEEDED_ID = "seeded id";

    /**
     * Returns a valid serialized entity payload for an update message.
     *
     * <p>
     * The payload is the full replacement model, id included, exactly as an
     * {@code Updated} event publishes it: the consumer refuses an update whose
     * payload carries no id or another id than the message's target.
     * </p>
     *
     * @param  id the target id the message carries
     * @return    a valid update payload carrying {@code id}
     */
    String getUpdatePayload(String id);

    /**
     * Sends a save command and awaits the persisted row.
     */
    @Test
    @DisplayName("A save message persists a row")
    default void shouldPersistRowWhenSaveMessageReceived() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());

        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(rowCount()).as("saved row count").isEqualTo(1L));
        Assertions.assertTrue(rowCount() == 1L && storedUnderMessageTenant(),
            () -> "the save message should persist exactly one row, under tenant " + getMessageTenant());
    }

    /**
     * Sends a save then an update command; the command must be accepted and the
     * row it targets must remain the only one.
     */
    @Test
    @DisplayName("An update message updates the persisted row")
    default void shouldUpdateRowWhenUpdateMessageReceived() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());
        await().atMost(MESSAGING_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as(SEEDED_ID).isNotNull());

        final String id = firstId();
        sendMessage(EventType.UPDATED, UPDATE, id, getUpdatePayload(id));

        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(rowCount()).as("row count after update").isEqualTo(1L));
        Assertions.assertTrue(rowCount() == 1L && id.equals(firstId()),
            "the update message should keep exactly one row, the one it targeted");
    }

    /**
     * Sends a save then a delete command and awaits the row's removal.
     */
    @Test
    @DisplayName("A delete message removes the persisted row")
    default void shouldRemoveRowWhenDeleteMessageReceived() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());
        await().atMost(MESSAGING_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as(SEEDED_ID).isNotNull());

        final String id = firstId();
        sendMessage(EventType.DELETED, DELETE, id, "");

        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(remainingRowCount()).as("visible rows after delete").isZero());
        Assertions.assertTrue(remainingRowCount() == 0L, "the delete message should remove the row from view");
    }

    private boolean storedUnderMessageTenant() {

        final String tenant = getMessageTenant();
        final String tenantColumn = getTenantColumn();

        return tenant == null || tenantColumn == null || rowCountOfTenant(tenantColumn, tenant) == 1L;
    }
}
