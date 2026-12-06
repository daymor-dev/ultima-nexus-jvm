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
import java.util.List;
import java.util.Objects;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.test.functional.spring.messaging.FTMessagingActionTest.MessagingActionInvocation;

/**
 * Functional test interface for a business-action <em>command</em> driven over reactive messaging - the non-blocking
 * peer of {@link FTMessagingActionTest}.
 *
 * <p>
 * A reactive message-driven entity carrying a self-mutation or {@code void} action generates a
 * {@code {entity}{Action}} function that rebuilds the action's command from the inbound payload and subscribes to the
 * action's reactive use case, with no controller. This suite seeds a row over the save function, then walks every
 * action the generator supplies: it sends the action command carrying the seeded id and asserts the row's persisted
 * text carries the command's mutated value, proving the command reached the use case and committed. The assertions
 * run through the application's {@link DatabaseClient} because a message-driven entity exposes no read endpoint, and
 * every wait is bounded by {@link #MESSAGING_ACTION_TIMEOUT}.
 * </p>
 *
 * {@snippet :
 * class TelemetryMessagingFT implements FTReactiveMessagingActionTest {
 *
 *     @Override
 *     public List<MessagingActionInvocation> messagingActionInvocations() {
 *
 *         return List
 *             .of(new MessagingActionInvocation("Rename", "{\"id\":\"{id}\",\"newMetric\":\"cpu.temp\"}", "cpu.temp"));
 *     }
 *
 *     // ... the ReactiveMessagingTestHarness accessors, supplied by the generator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTMessagingActionTest
 * @since  0.9.0
 */
public interface FTReactiveMessagingActionTest extends ReactiveMessagingTestHarness {

    /** The save function operation suffix used to seed the target row. */
    String SAVE_OPERATION = "Save";

    /** The placeholder the generator emits in a command template for the seeded id. */
    String ID_PLACEHOLDER = "{id}";

    /** The maximum wait for a function to process a message. */
    Duration MESSAGING_ACTION_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Returns the action commands to exercise, each carrying the function operation suffix (for example
     * {@code "Rename"}), the serialized command template with an {@link #ID_PLACEHOLDER} for the seeded id, and the
     * mutated value the persisted row must carry afterwards.
     *
     * @return the action invocations; never empty when this suite is mixed in
     */
    List<MessagingActionInvocation> messagingActionInvocations();

    /**
     * Seeds a row and drives every generated action command over reactive messaging, asserting each mutation
     * persists.
     */
    @Test
    @DisplayName("Each reactive message-driven business action command mutates the persisted row")
    default void shouldRunEachActionCommandOverReactiveMessaging() {

        for (final MessagingActionInvocation invocation: messagingActionInvocations()) {

            assertActionCommand(invocation);
        }
    }

    private void assertActionCommand(final MessagingActionInvocation invocation) {

        clearTable();
        sendMessage(EventType.CREATED, SAVE_OPERATION, "", getSavePayload());
        Awaitility.await().atMost(MESSAGING_ACTION_TIMEOUT).until(() -> firstId() != null);

        final String id = Objects.requireNonNull(firstId(), "the save function persisted no row");
        final String command = invocation.commandTemplate().replace(ID_PLACEHOLDER, id);
        sendMessage(EventType.UPDATED, invocation.operationSuffix(), id, command);

        Awaitility.await()
            .atMost(MESSAGING_ACTION_TIMEOUT)
            .until(() -> rowText(id).contains(invocation.mutatedValue()));

        Assertions.assertTrue(rowText(id).contains(invocation.mutatedValue()),
            () -> "action command " + invocation.operationSuffix() + " did not persist " + invocation.mutatedValue());
    }
}
