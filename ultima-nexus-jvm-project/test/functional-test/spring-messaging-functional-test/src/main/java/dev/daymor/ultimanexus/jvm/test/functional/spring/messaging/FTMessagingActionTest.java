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

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Functional test interface for a business-action <em>command</em> driven over
 * messaging — the broker-neutral peer of {@code POST /{id}/{action}}.
 *
 * <p>
 * A message-driven entity carrying a self-mutation, void, or static-factory
 * action generates a {@code {entity}{Action}} consumer that deserializes the
 * inbound payload into the action's command and drives the same use case a
 * controller would, with no controller. This suite seeds a row over the save
 * command, then walks every action the generator supplies: it sends the action
 * command carrying the seeded id, then asserts the row's persisted text carries
 * the command's mutated value — proving the command reached the use case and
 * committed. The assertions run over JDBC because a message-driven entity
 * exposes no read endpoint.
 * </p>
 *
 * {@snippet :
 * class ReinstatementMessagingFT implements FTMessagingActionTest {
 *
 *     @Override
 *     public List<MessagingActionInvocation> messagingActionInvocations() {
 *
 *         return List.of(new MessagingActionInvocation("Relabel", "{\"id\":\"{id}\",\"newLabel\":\"weekly-batch\"}",
 *             "weekly-batch"));
 *     }
 *
 *     // ... the MessagingTestHarness accessors, supplied by the generator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingTestHarness
 * @since  0.9.0
 */
public interface FTMessagingActionTest extends MessagingTestHarness {

    /** The save consumer operation suffix used to seed the target row. */
    String SAVE_OPERATION = "Save";

    /** The placeholder the generator emits in a command template for the seeded id. */
    String ID_PLACEHOLDER = "{id}";

    /** The maximum wait for a consumer to process a message. */
    Duration MESSAGING_ACTION_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Returns the action commands to exercise, each carrying the consumer
     * operation suffix (for example {@code "Relabel"}), the serialized command
     * template with an {@link #ID_PLACEHOLDER} for the seeded id, and the mutated
     * value the persisted row must carry afterwards.
     *
     * @return the action invocations; never empty when this suite is mixed in
     */
    List<MessagingActionInvocation> messagingActionInvocations();

    /**
     * Seeds a row and drives every generated action command over messaging,
     * asserting each mutation persists.
     */
    @Test
    @DisplayName("Each message-driven business action command mutates the persisted row")
    default void shouldRunEachActionCommandOverMessaging() {

        for (final MessagingActionInvocation invocation: messagingActionInvocations()) {

            assertActionCommand(invocation);
        }
    }

    private void assertActionCommand(final MessagingActionInvocation invocation) {

        clearTable();
        sendMessage(EventType.CREATED, SAVE_OPERATION, "", getSavePayload());
        Awaitility.await().atMost(MESSAGING_ACTION_TIMEOUT).until(() -> firstId() != null);

        final String id = firstId();
        final String command = invocation.commandTemplate().replace(ID_PLACEHOLDER, id);
        sendMessage(EventType.UPDATED, invocation.operationSuffix(), id, command);

        Awaitility.await()
            .atMost(MESSAGING_ACTION_TIMEOUT)
            .until(() -> rowText(id).contains(invocation.mutatedValue()));

        Assertions.assertTrue(rowText(id).contains(invocation.mutatedValue()),
            () -> "action command " + invocation.operationSuffix() + " did not persist " + invocation.mutatedValue());
    }

    /**
     * Returns the seeded row rendered as text, so a mutated-value substring match
     * is column-agnostic.
     *
     * @param  id the seeded row id
     * @return    the row's columns concatenated as text, or {@code ""} when absent
     */
    private String rowText(final String id) {

        final List<String> rows
            = jdbc().query("SELECT * FROM " + getTableName() + " WHERE id = ?::uuid", (resultSet, rowNum) -> {

                final int columns = resultSet.getMetaData().getColumnCount();
                final StringBuilder text = new StringBuilder();

                for (int column = 1; column <= columns; column++) {

                    text.append(resultSet.getString(column)).append('|');
                }
                return text.toString();
            }, id);

        if (rows.isEmpty()) {

            return "";
        }
        return rows.get(0);
    }

    /**
     * A single message-driven action command to exercise.
     *
     * @param  operationSuffix the consumer operation suffix (for example
     *                         {@code "Relabel"})
     * @param  commandTemplate the serialized command with an
     *                         {@link #ID_PLACEHOLDER} for the seeded id
     * @param  mutatedValue    the value the persisted row must carry after the
     *                         command runs
     * @author                 Malcolm Rozé
     * @since                  0.9.0
     */
    record MessagingActionInvocation(String operationSuffix, String commandTemplate, String mutatedValue) {

    }
}
