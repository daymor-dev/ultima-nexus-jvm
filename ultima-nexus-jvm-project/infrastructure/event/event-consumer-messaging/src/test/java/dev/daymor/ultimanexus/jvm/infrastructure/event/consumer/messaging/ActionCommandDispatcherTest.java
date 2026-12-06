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

package dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ActionCommandDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ActionCommandDispatcherTest {

    /** Serialized payload carried by the inbound message. */
    private static final String PAYLOAD = "serialized-command";

    /** Entity-type routing discriminator carried by the message. */
    private static final String ENTITY_TYPE = "OrderEntity";

    /** Fixed publish instant carried by the message. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** Sample tenant carried by the tenant-bearing message. */
    private static final String TENANT = "acme";

    /** The id the command targets. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** The tracking number the sample command carries. */
    private static final String TRACKING = "TRACK-1";

    /** Inbound mapper rebuilding the command from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The action use case the command drives. */
    @Mock
    private Invocable<ShipCommand, String> useCase;

    @Test
    void shouldRebuildCommandAndInvokeUseCaseWhenCommandReceived() {

        final ShipCommand command = new ShipCommand(ID, TRACKING);
        final EventMessage message = message();
        given(mapper.toModel(message, ShipCommand.class)).willReturn(command);

        dispatcher().onCommand(message);

        then(useCase).should().invoke(command);
    }

    @Test
    void shouldBindMessageTenantForTheCommandDurationAndClearAfter() {

        final ShipCommand command = new ShipCommand(ID, TRACKING);
        final EventMessage message = tenantMessage();
        given(mapper.toModel(message, ShipCommand.class)).willReturn(command);
        final RecordingTenantBinder binder = new RecordingTenantBinder();

        new ActionCommandDispatcher<>(mapper, ShipCommand.class, useCase, binder).onCommand(message);

        assertThat(binder.bound).as("the message tenant is bound for the command").containsExactly(TENANT);
        assertThat(binder.cleared).as("the binding is cleared after the command").isTrue();
        then(useCase).should().invoke(command);
    }

    private ActionCommandDispatcher<ShipCommand> dispatcher() {

        return new ActionCommandDispatcher<>(mapper, ShipCommand.class, useCase);
    }

    private static EventMessage message() {

        return new EventMessage(EventType.UPDATED, ENTITY_TYPE, ID.toString(), PAYLOAD, WHEN);
    }

    private static EventMessage tenantMessage() {

        return new EventMessage(EventType.UPDATED, ENTITY_TYPE, ID.toString(), PAYLOAD, WHEN, TENANT);
    }

    /** Records every tenant bound and whether the scope was closed. */
    private static final class RecordingTenantBinder implements InboundTenantBinder {

        /** The tenants passed to {@link #bind(String)}. */
        private final List<String> bound = new ArrayList<>();

        /** Whether the returned scope was closed. */
        private boolean cleared;

        @Override
        public Scope bind(final @Nullable String tenant) {

            if (tenant != null) {

                bound.add(tenant);
            }
            return () -> cleared = true;
        }
    }

    /**
     * A sample action command carrying the target id and a parameter.
     *
     * @param id             the target entity id.
     * @param trackingNumber the action parameter.
     */
    private record ShipCommand(UUID id, String trackingNumber) {

    }
}
