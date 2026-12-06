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
 * Verifies a store-free messaging entity relays an update command as exactly one
 * {@code Updated} event carrying the command's payload under the targeted id.
 *
 * <p>
 * A store-free entity keeps no row to update, so the command's outcome is the
 * published event alone. The suite sends an update command for a fresh id and
 * asserts the event carries that same id — the adapter must stamp the target,
 * not assign a new identity — together with every field of the payload.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(properties = "spring.cloud.function.definition=telemetrySignalUpdate")
 * class TelemetrySignalMessagingFT implements FTMessagingRelayUpdateTest {
 *
 *     @Override
 *     public String getUpdatePayload(String id) {
 *
 *         return "{\"id\":\"" + id + "\",\"kind\":\"battery-low\"}";
 *     }
 *
 *     // ... the MessagingRelayHarness hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingRelayHarness
 * @since  0.9.0
 */
public interface FTMessagingRelayUpdateTest extends MessagingRelayHarness {

    /** The update consumer operation suffix. */
    String UPDATE = "Update";

    /**
     * Returns a valid serialized entity payload for an update command.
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
     * Sends an update command and asserts the single {@code Updated} event it is
     * relayed as.
     *
     * @throws InterruptedException if awaiting the event is interrupted
     */
    @Test
    @DisplayName("An update message is relayed as one Updated event for the targeted id")
    default void shouldRelayUpdatedEventWhenUpdateMessageReceived() throws InterruptedException {

        final String id = newTargetId();
        sendMessage(EventType.UPDATED, UPDATE, id, getUpdatePayload(id));

        final @Nullable EntityEvent<?> relayed = getRelayedEventRecorder().awaitNext(EventType.UPDATED, RELAY_TIMEOUT);
        final long duplicates = getRelayedEventRecorder().pending(EventType.UPDATED);

        Assertions.assertTrue(
            relayed != null
                && id.equals(relayedId(relayed))
                && carriesPayload(relayed, getUpdatePayload(id))
                && duplicates == 0L,
            () -> "the update of "
                + id
                + " should be relayed once as an Updated event carrying "
                + getUpdatePayload(id)
                + "; got "
                + describe(relayed)
                + " and "
                + duplicates
                + " further Updated event(s)");
    }
}
