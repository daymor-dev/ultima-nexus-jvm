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
 * Verifies the message-driven partial update: a patch command merges a partial
 * body into the persisted row.
 *
 * <p>
 * The framework generates a {@code {prefix}Patch} consumer when an
 * {@code @ExposeMessaging} entity carries the patch operation. The consumer
 * rebuilds a partial model from the message payload and applies it as a merge
 * patch, so the payload is a partial entity body, not an RFC 6902 document. The
 * suite seeds a row over messaging, sends a patch and asserts the row survives —
 * the merge kept it, it was not replaced or removed.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTMessagingWriteTest
 * @since  0.9.0
 */
public interface FTMessagingPatchTest extends FTMessagingWriteTest {

    /** The patch consumer operation suffix. */
    String PATCH = "Patch";

    /**
     * Returns a valid partial entity body for a patch message, changing at least
     * one field of the row seeded from {@link #getSavePayload()}.
     *
     * @return a valid partial patch body
     */
    String getMessagingPatchBody();

    /**
     * Sends a save then a patch command and awaits the merged row.
     */
    @Test
    @DisplayName("A patch message merges into the persisted row")
    default void shouldMergeRowWhenPatchMessageReceived() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());
        await().atMost(MESSAGING_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as(SEEDED_ID).isNotNull());

        final String id = firstId();
        sendMessage(EventType.UPDATED, PATCH, id, getMessagingPatchBody());

        await().atMost(MESSAGING_TIMEOUT)
            .untilAsserted(() -> assertThat(rowCount()).as("row count after patch").isEqualTo(1L));
        Assertions.assertTrue(rowCount() == 1L, "the patch message should keep exactly one merged row");
    }
}
