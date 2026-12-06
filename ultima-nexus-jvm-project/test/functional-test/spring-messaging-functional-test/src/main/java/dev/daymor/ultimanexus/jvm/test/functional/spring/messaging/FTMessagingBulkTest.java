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
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Verifies the message-driven body-driven bulk commands: a {@code saveAll}
 * batch persists every item and a {@code deleteAllById} batch removes them,
 * both with no HTTP request.
 *
 * <p>
 * The framework generates a {@code {prefix}SaveAll} and a
 * {@code {prefix}DeleteAll} consumer for a {@code @Bulk} +
 * {@code @ExposeMessaging} entity in place of the {@code POST /{collection}/bulk}
 * endpoints. The suite sends the batch of items as a JSON-array payload and
 * asserts the whole batch is persisted, then sends the ids as a JSON array and
 * asserts the rows are gone, each stage asserted directly against the table
 * because a message-driven entity exposes no read endpoint.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 * import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
 *
 * @SpringBootTest(properties = "spring.cloud.function.definition=manifestSaveAll;manifestDeleteAll")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
 * })
 * class ManifestMessagingFT implements FTMessagingBulkTest {
 *     // template hooks from MessagingTestHarness + getMessagingBulkSavePayload
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingTestHarness
 * @since  0.9.0
 */
public interface FTMessagingBulkTest extends MessagingTestHarness {

    /** The save-all consumer operation suffix. */
    String SAVE_ALL = "SaveAll";

    /** The delete-all consumer operation suffix. */
    String DELETE_ALL = "DeleteAll";

    /** Maximum wait for a bulk consumer to process a message. */
    Duration MESSAGING_BULK_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Returns the serialized {@code {"items":[...]}}-free JSON array of valid save
     * bodies the {@code saveAll} command carries — the same items a REST bulk
     * {@code POST} would send.
     *
     * @return a JSON array of valid save payloads
     */
    String getMessagingBulkSavePayload();

    /**
     * Returns how many items {@link #getMessagingBulkSavePayload()} carries, the
     * row count the batch save is expected to produce.
     *
     * @return the batch size
     */
    int getMessagingBulkSize();

    /**
     * Sends a batch save-all command and awaits every row landing, then sends a
     * delete-all command carrying the persisted ids and awaits their removal.
     */
    @Test
    @DisplayName("A saveAll message persists the batch and a deleteAll message removes it")
    default void shouldSaveThenDeleteBatchWhenBulkMessagesReceived() {

        sendMessage(EventType.CREATED, SAVE_ALL, "", getMessagingBulkSavePayload());
        await().atMost(MESSAGING_BULK_TIMEOUT)
            .untilAsserted(() -> assertThat(rowCount()).as("batch saved").isEqualTo((long) getMessagingBulkSize()));

        final List<String> ids = allIds();
        sendMessage(EventType.DELETED, DELETE_ALL, "", getMessageSerializer().serialize(ids));
        await().atMost(MESSAGING_BULK_TIMEOUT)
            .untilAsserted(() -> assertThat(remainingRowCount()).as("batch deleted").isZero());

        Assertions.assertTrue(remainingRowCount() == 0L, "the deleteAll message should remove every batch row");
    }
}
