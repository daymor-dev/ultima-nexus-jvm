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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Verifies a store-free messaging entity relays a delete command as exactly one
 * {@code Deleted} event naming the targeted id.
 *
 * <p>
 * A store-free entity has no row to remove, so a delete is observable only as
 * the event that tells downstream consumers to forget the id. The suite sends a
 * delete command for a fresh id and asserts the event carries that id.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(properties = "spring.cloud.function.definition=telemetrySignalDelete")
 * class TelemetrySignalMessagingFT implements FTMessagingRelayDeleteTest {
 *     // template hooks from MessagingRelayHarness
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingRelayHarness
 * @since  0.9.0
 */
public interface FTMessagingRelayDeleteTest extends MessagingRelayHarness {

    /** The delete consumer operation suffix. */
    String DELETE = "Delete";

    /**
     * Sends a delete command and asserts the single {@code Deleted} event it is
     * relayed as.
     *
     * @throws InterruptedException if awaiting the event is interrupted
     */
    @Test
    @DisplayName("A delete message is relayed as one Deleted event for the targeted id")
    default void shouldRelayDeletedEventWhenDeleteMessageReceived() throws InterruptedException {

        final String id = newTargetId();
        sendMessage(EventType.DELETED, DELETE, id, "");

        final @Nullable EntityEvent<?> relayed = getRelayedEventRecorder().awaitNext(EventType.DELETED, RELAY_TIMEOUT);
        final long duplicates = getRelayedEventRecorder().pending(EventType.DELETED);

        Assertions.assertTrue(relayed != null && id.equals(relayedId(relayed)) && duplicates == 0L,
            () -> "the delete of "
                + id
                + " should be relayed once as a Deleted event; got "
                + describe(relayed)
                + " and "
                + duplicates
                + " further Deleted event(s)");
    }
}
