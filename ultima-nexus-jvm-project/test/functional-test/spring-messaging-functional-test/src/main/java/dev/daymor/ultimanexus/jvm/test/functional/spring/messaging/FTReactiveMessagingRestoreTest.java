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
import java.util.Objects;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Verifies the reactive message-driven soft-delete restore: a delete then a restore command round-trips a
 * soft-deleting row out of and back into visibility, and the delete never removes the row - the non-blocking peer of
 * {@link FTMessagingRestoreTest}.
 *
 * <p>
 * The framework generates a {@code {prefix}Restore} {@code Function<Flux<Message>, Mono<Void>>} when a
 * soft-deleting, restorable {@code @ExposeReactiveMessaging} entity can be deleted. The suite seeds a row over the
 * save function, soft-deletes it - the row leaves the default-visible view but stays in the table - then restores it
 * by id and waits for it to be visible again. A reactive function swallows a refused message instead of failing the
 * sender, so each step is proven by its effect on the table.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(properties = "spring.cloud.function.definition=dossierSave;dossierDelete;dossierRestore")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
 * })
 * class DossierMessagingFT implements FTReactiveMessagingWriteTest, FTReactiveMessagingRestoreTest {
 *     // template hooks from ReactiveMessagingTestHarness
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveMessagingTestHarness
 * @see    FTMessagingRestoreTest
 * @since  0.9.0
 */
public interface FTReactiveMessagingRestoreTest extends ReactiveMessagingTestHarness {

    /** The save function operation suffix used to seed the row. */
    String RESTORE_SEED_OPERATION = "Save";

    /** The delete function operation suffix. */
    String RESTORE_DELETE_OPERATION = "Delete";

    /** The restore function operation suffix. */
    String RESTORE_OPERATION = "Restore";

    /** Maximum wait for a function to process a message. */
    Duration RESTORE_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Seeds a row, soft-deletes it, then sends a restore command and awaits the row's return to visibility.
     */
    @Test
    @DisplayName("A reactive restore message returns a soft-deleted row to visibility")
    default void shouldRestoreRowWhenReactiveRestoreMessageReceived() {

        final String id = seedAndSoftDelete();

        sendMessage(EventType.CREATED, RESTORE_OPERATION, id, "");
        await().atMost(RESTORE_TIMEOUT)
            .untilAsserted(() -> assertThat(visibleRowCount()).as("visible after restore").isEqualTo(1L));

        Assertions.assertEquals(1L, rowCount(), "the restore message should show the same row again");
    }

    private String seedAndSoftDelete() {

        sendMessage(EventType.CREATED, RESTORE_SEED_OPERATION, "", getSavePayload());
        await().atMost(RESTORE_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as("seeded id").isNotNull());

        final String id = Objects.requireNonNull(firstId(), "the save function persisted no row");
        sendMessage(EventType.DELETED, RESTORE_DELETE_OPERATION, id, "");
        await().atMost(RESTORE_TIMEOUT)
            .untilAsserted(() -> assertThat(visibleRowCount()).as("visible after delete").isZero());
        assertThat(rowCount()).as("the delete message hides the row, never removes it").isEqualTo(1L);
        return id;
    }
}
