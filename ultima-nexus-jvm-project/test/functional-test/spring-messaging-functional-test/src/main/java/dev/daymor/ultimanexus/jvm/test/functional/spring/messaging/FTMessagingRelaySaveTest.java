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
 * Verifies a store-free messaging entity relays a save command as exactly one
 * {@code Created} event carrying the command's payload and a fresh identity.
 *
 * <p>
 * The framework generates a {@code {prefix}Save} consumer for a
 * {@code @ExposeMessaging(direction = "BOTH")} entity with no relational store,
 * and an output adapter that publishes the saved entity instead of persisting
 * it. The suite sends a save command through the test binder and asserts the
 * published event: its type, the payload fields it carries, the identity the
 * adapter assigned, and that the save was published once rather than twice.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 * import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
 *
 * @SpringBootTest(properties = "spring.cloud.function.definition=telemetrySignalSave")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class, RelayEventRecorderTestConfig.class
 * })
 * class TelemetrySignalMessagingFT implements FTMessagingRelaySaveTest {
 *     // template hooks from MessagingRelayHarness
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingRelayHarness
 * @since  0.9.0
 */
public interface FTMessagingRelaySaveTest extends MessagingRelayHarness {

    /** The save consumer operation suffix. */
    String SAVE = "Save";

    /**
     * Sends a save command and asserts the single {@code Created} event it is
     * relayed as.
     *
     * @throws InterruptedException if awaiting the event is interrupted
     */
    @Test
    @DisplayName("A save message is relayed as one Created event carrying its payload")
    default void shouldRelayCreatedEventWhenSaveMessageReceived() throws InterruptedException {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());

        final @Nullable EntityEvent<?> relayed = getRelayedEventRecorder().awaitNext(EventType.CREATED, RELAY_TIMEOUT);
        final long duplicates = getRelayedEventRecorder().pending(EventType.CREATED);

        Assertions.assertTrue(
            relayed != null
                && carriesPayload(relayed, getSavePayload())
                && relayedId(relayed) != null
                && duplicates == 0L,
            () -> "the save of "
                + getSavePayload()
                + " should be relayed once as a Created event with an identity;"
                + " got "
                + describe(relayed)
                + " and "
                + duplicates
                + " further Created event(s)");
    }
}
