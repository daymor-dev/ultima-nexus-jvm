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

import java.time.Duration;
import java.util.Objects;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Verifies the reactive message-driven write lifecycle: a save, an update and a delete command each land in the
 * entity's table with no HTTP request - the non-blocking peer of {@link FTMessagingWriteTest}.
 *
 * <p>
 * The framework generates a {@code {prefix}Save} / {@code {prefix}Update} / {@code {prefix}Delete}
 * {@code Function<Flux<Message>, Mono<Void>>} for a {@code @ExposeReactiveMessaging} entity in place of a controller.
 * The suite feeds an {@code EventMessage} into each through the test binder and asserts the row count against the real
 * table through the application's {@code DatabaseClient}, because the entity exposes no read endpoint. The function
 * processes asynchronously, so every assertion awaits the write within {@link #MESSAGING_TIMEOUT}.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(properties = "spring.cloud.function.definition=telemetrySave;telemetryUpdate;telemetryDelete")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
 * })
 * class TelemetryMessagingFT implements FTReactiveMessagingWriteTest {
 *     // template hooks from ReactiveMessagingTestHarness
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveMessagingTestHarness
 * @see    FTMessagingWriteTest
 * @since  0.9.0
 */
public interface FTReactiveMessagingWriteTest extends ReactiveMessagingTestHarness {

    /** The save function operation suffix. */
    String SAVE = "Save";

    /** The update function operation suffix. */
    String UPDATE = "Update";

    /** The delete function operation suffix. */
    String DELETE = "Delete";

    /** Maximum wait for a function to process a message. */
    Duration MESSAGING_TIMEOUT = Duration.ofSeconds(15);

    /** Assertion label for the id read back after a seed. */
    String SEEDED_ID = "seeded id";

    /**
     * Returns a valid serialized entity payload for an update message.
     *
     * <p>
     * The payload is the full replacement model, id included, exactly as an {@code Updated} event publishes it: the
     * function refuses an update whose payload carries no id or another id than the message's target.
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
    @DisplayName("A reactive save message persists a row")
    default void shouldPersistRowWhenReactiveSaveMessageReceived() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());

        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(rowCount()).as("saved row count").isEqualTo(1L));
        Assertions.assertTrue(rowCount() == 1L, "the save message should persist exactly one row");
    }

    /**
     * Sends a save then an update command; the command must be accepted and the row it targets must remain the only
     * one.
     */
    @Test
    @DisplayName("A reactive update message updates the persisted row")
    default void shouldUpdateRowWhenReactiveUpdateMessageReceived() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());
        await().atMost(MESSAGING_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as(SEEDED_ID).isNotNull());

        final String id = Objects.requireNonNull(firstId(), SEEDED_ID);
        sendMessage(EventType.UPDATED, UPDATE, id, getUpdatePayload(id));

        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(rowCount()).as("row count after update").isEqualTo(1L));
        Assertions.assertTrue(rowCount() == 1L && id.equals(firstId()),
            "the update message should keep exactly one row, the one it targeted");
    }

    /**
     * Sends a save then a delete command and awaits the row's removal - from view, for a soft-deleting entity.
     */
    @Test
    @DisplayName("A reactive delete message removes the persisted row")
    default void shouldRemoveRowWhenReactiveDeleteMessageReceived() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());
        await().atMost(MESSAGING_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as(SEEDED_ID).isNotNull());

        final String id = Objects.requireNonNull(firstId(), SEEDED_ID);
        sendMessage(EventType.DELETED, DELETE, id, "");

        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(remainingRowCount()).as("visible rows after delete").isZero());
        Assertions.assertTrue(remainingRowCount() == 0L, "the delete message should remove the row from view");
    }
}
