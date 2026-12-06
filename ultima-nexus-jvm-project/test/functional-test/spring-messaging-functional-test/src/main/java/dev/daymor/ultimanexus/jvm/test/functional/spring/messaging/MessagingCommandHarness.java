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

import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.messaging.support.MessageBuilder;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * The template hooks every message-driven functional test supplies to send a
 * command into a generated consumer, whatever the entity's output is.
 *
 * <p>
 * A message-driven entity publishes no HTTP controller, so its functional test
 * feeds an {@link EventMessage} into the generated consumer through the Spring
 * Cloud Stream {@link InputDestination}. This interface carries only that
 * sending half: {@link MessagingTestHarness} adds the table the write lands in
 * for an entity that persists, and {@link MessagingRelayHarness} adds the
 * published events for a store-free entity that relays each command as an
 * event instead.
 * </p>
 *
 * {@snippet :
 * class TelemetrySignalMessagingFT implements FTMessagingRelaySaveTest {
 *
 *     @Autowired
 *     private InputDestination input;
 *
 *     @Override
 *     public InputDestination getInput() {
 *
 *         return input;
 *     }
 *
 *     @Override
 *     public String getConsumerPrefix() {
 *
 *         return "telemetrySignal";
 *     }
 *
 *     // ... getMessageSerializer(), getEntityType(), getSavePayload()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingTestHarness
 * @see    MessagingRelayHarness
 * @since  0.9.0
 */
public interface MessagingCommandHarness {

    /**
     * Returns the test binder input a message is sent through.
     *
     * @return the test binder input destination
     */
    InputDestination getInput();

    /**
     * Returns the application serializer that builds a message's inner payload.
     *
     * @return the application serializer
     */
    BaseSerializer<String> getMessageSerializer();

    /**
     * Returns the {@code entityType} discriminator the consumer routes on — the
     * generated entity's simple name (for example {@code "DispatchEntity"}).
     *
     * @return the entity-type discriminator carried by every message
     */
    String getEntityType();

    /**
     * Returns the decapitalized entity name the generated consumer beans are
     * named from, used to build the {@code {prefix}{Operation}-in-0} binding a
     * message is sent to.
     *
     * @return the consumer bean-name prefix
     */
    String getConsumerPrefix();

    /**
     * Returns a valid serialized entity payload for a save message — the same
     * body a REST {@code POST} would carry.
     *
     * @return a valid save payload
     */
    String getSavePayload();

    /**
     * Returns the recorder of the failures the consumers report, which
     * {@link #sendMessage(EventType, String, String, String)} checks after every
     * command.
     *
     * @return the consumer failure recorder
     */
    MessagingFailureRecorder getFailureRecorder();

    /**
     * Returns the tenant every command of the suite is published under, carried
     * in the message's {@link EventMessage#tenant()}, or {@code null} when the
     * entity belongs to no tenant. The consumer binds the message's tenant for
     * the write, so a {@code @TenantScoped} entity's generated suite returns the
     * tenant it runs as.
     *
     * @return the suite's tenant, or {@code null} for none
     */
    default @Nullable String getMessageTenant() {

        return null;
    }

    /**
     * Sends an {@link EventMessage} to the consumer bound to {@code {prefix}{operation}-in-0}.
     *
     * <p>
     * A test binder with no explicit destination binds each consumer to its own
     * binding name, so the operation's binding doubles as its destination. The
     * binder dispatches on the sending thread, so a consumer that refuses the
     * command has reported it by the time {@code send} returns; the command then
     * fails the test with the refusal's cause, instead of passing as a command
     * that happened to change nothing.
     * </p>
     *
     * @param type      the lifecycle type the message carries
     * @param operation the consumer operation suffix (for example {@code "Save"})
     * @param entityId  the target id, empty for a create
     * @param payload   the serialized inner body, empty when the operation carries none
     */
    default
        void sendMessage(final EventType type, final String operation, final String entityId, final String payload) {

        final String destination = getConsumerPrefix() + operation + "-in-0";
        final EventMessage message
            = new EventMessage(type, getEntityType(), entityId, payload, Instant.now(), getMessageTenant());
        final MessagingFailureRecorder failures = getFailureRecorder();
        failures.clear();
        getInput().send(MessageBuilder.withPayload(message).build(), destination);
        Assertions.assertTrue(failures.failures().isEmpty(),
            () -> "the " + operation + " command for " + getEntityType() + " was refused:" + failures.describe());
    }
}
