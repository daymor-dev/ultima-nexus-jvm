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
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The template hooks and shared assertions of a store-free messaging entity's
 * functional test — one whose inbound commands are relayed as published events
 * rather than persisted.
 *
 * <p>
 * A {@code @ExposeMessaging(direction = "BOTH")} entity with no relational store
 * is a {@code message in -> service -> event out} processor: its output adapter
 * assigns the identity and publishes a {@code Created} / {@code Updated} /
 * {@code Deleted} event for each write. The relay suites send a command through
 * the {@link MessagingCommandHarness} hooks and assert the matching event was
 * published exactly once, carrying the command's payload and target id. The
 * store-free output adapter assigns a {@code UUID} identity, so a target id is a
 * fresh {@code UUID}.
 * </p>
 *
 * {@snippet :
 * class TelemetrySignalMessagingFT implements FTMessagingRelaySaveTest {
 *
 *     @Autowired
 *     private RelayedEventRecorder recorder;
 *
 *     @Override
 *     public RelayedEventRecorder getRelayedEventRecorder() {
 *
 *         return recorder;
 *     }
 *
 *     // ... the MessagingCommandHarness accessors, supplied by the generator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RelayedEventRecorder
 * @since  0.9.0
 */
public interface MessagingRelayHarness extends MessagingCommandHarness {

    /** Maximum wait for a consumer to relay a command as an event. */
    Duration RELAY_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Returns the recorder capturing the events the application publishes.
     *
     * @return the relayed-event recorder
     */
    RelayedEventRecorder getRelayedEventRecorder();

    /**
     * Clears the recorder before each test so one command's events do not leak
     * into the next assertion.
     */
    @BeforeEach
    default void clearRelayedEvents() {

        getRelayedEventRecorder().clear();
    }

    /**
     * Returns a fresh target id for an update or delete command.
     *
     * @return a new {@code UUID} as text
     */
    default String newTargetId() {

        return UUID.randomUUID().toString();
    }

    /**
     * Returns whether the relayed event's entity carries every field of the
     * command payload with the value the payload sent.
     *
     * <p>
     * Both sides are read through the application's own serializer into plain
     * maps, so the comparison is independent of the entity's Java shape and
     * of how the serializer formats a value.
     * </p>
     *
     * @param  event   the relayed event
     * @param  payload the serialized command payload
     * @return         {@code true} when every payload field is carried unchanged
     */
    default boolean carriesPayload(final EntityEvent<?> event, final String payload) {

        final Map<?, ?> sent = fields(payload);
        final Map<?, ?> relayed = fields(getMessageSerializer().serialize(event.entity()));
        return !sent.isEmpty() && relayed.entrySet().containsAll(sent.entrySet());
    }

    /**
     * Returns the identity the relayed event's entity carries, as text.
     *
     * @param  event the relayed event
     * @return       the entity id as text, or {@code null} when it carries none
     */
    default @Nullable String relayedId(final EntityEvent<?> event) {

        @Nullable
        String id = null;

        if (event.entity() instanceof final Identifiable<?> identifiable && identifiable.getId() != null) {

            id = String.valueOf(identifiable.getId());
        }
        return id;
    }

    /**
     * Describes a relayed event for a failure message.
     *
     * @param  event the relayed event, or {@code null} when none arrived
     * @return       a readable description
     */
    default String describe(final @Nullable EntityEvent<?> event) {

        if (event == null) {

            return "no event within " + RELAY_TIMEOUT;
        }
        return event.type() + " carrying " + getMessageSerializer().serialize(event.entity());
    }

    private Map<?, ?> fields(final String json) {

        final Map<?, ?> parsed = getMessageSerializer().deserialize(json, Map.class);

        if (parsed == null) {

            return Map.of();
        }
        return parsed;
    }
}
