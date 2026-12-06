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
 * Verifies the reactive message-driven bulk replace: an {@code updateAll} command replaces the rows it names, with no
 * HTTP request.
 *
 * <p>
 * The framework generates a {@code {prefix}UpdateAll} {@code Function<Flux<Message>, Mono<Void>>} for a
 * {@code @Bulk(UPDATE_ALL)} + {@code @ExposeReactiveMessaging} entity in place of the {@code PUT /{collection}/bulk}
 * endpoint. A reactive function swallows a refused message instead of failing the sender, so the suite proves the
 * command by its effect: it seeds a row over the save function, sends a one-item batch replacing it with a changed
 * text column and waits, bounded by {@link #BULK_UPDATE_TIMEOUT}, for the row to carry the new value.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(properties = "spring.cloud.function.definition=manifestSave;manifestUpdateAll")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
 * })
 * class ManifestMessagingFT implements FTReactiveMessagingBulkUpdateTest {
 *     // template hooks from ReactiveMessagingTestHarness + getMessagingBulkUpdatePayload
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTReactiveMessagingBulkTest
 * @since  0.9.0
 */
public interface FTReactiveMessagingBulkUpdateTest extends ReactiveMessagingTestHarness {

    /** The save function operation suffix used to seed the row the batch targets. */
    String BULK_UPDATE_SEED_OPERATION = "Save";

    /** The update-all function operation suffix. */
    String UPDATE_ALL = "UpdateAll";

    /** Maximum wait for a bulk function to process a message. */
    Duration BULK_UPDATE_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Returns one item of the update-all batch: the full replacement model of the row {@code id}, changing one text
     * column to {@link #getMessagingBulkUpdatedValue()}.
     *
     * @param  id the id of the seeded row the item targets
     * @return    the replacement item
     */
    String getMessagingBulkUpdatePayload(String id);

    /**
     * Returns the value the batch writes, which the seeded row does not carry.
     *
     * @return the text the updated row must contain
     */
    String getMessagingBulkUpdatedValue();

    /**
     * Seeds a row, sends an update-all command replacing it and awaits the replaced value in the same row.
     */
    @Test
    @DisplayName("A reactive updateAll message replaces the persisted row it names")
    default void shouldReplaceRowWhenReactiveUpdateAllMessageReceived() {

        final String id = seedRow();
        sendMessage(EventType.UPDATED, UPDATE_ALL, "", "[" + getMessagingBulkUpdatePayload(id) + "]");

        await().atMost(BULK_UPDATE_TIMEOUT)
            .untilAsserted(
                () -> assertThat(rowText(id)).as("row after updateAll").contains(getMessagingBulkUpdatedValue()));
        Assertions.assertEquals(1L, rowCount(), "the updateAll message should replace the row, not add or remove one");
    }

    private String seedRow() {

        sendMessage(EventType.CREATED, BULK_UPDATE_SEED_OPERATION, "", getSavePayload());
        await().atMost(BULK_UPDATE_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as("seeded id").isNotNull());

        final String id = Objects.requireNonNull(firstId(), "the save function persisted no row");
        assertThat(rowText(id)).as("the seeded row must not carry the new value already")
            .doesNotContain(getMessagingBulkUpdatedValue());
        return id;
    }
}
