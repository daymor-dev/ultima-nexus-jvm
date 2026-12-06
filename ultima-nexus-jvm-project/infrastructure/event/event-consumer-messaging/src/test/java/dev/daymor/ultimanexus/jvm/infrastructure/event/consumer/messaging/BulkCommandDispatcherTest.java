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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link BulkCommandDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class BulkCommandDispatcherTest {

    /** Serialized array payload carried by the inbound messages. */
    private static final String PAYLOAD = "[serialized-items]";

    /** Entity-type routing discriminator carried by the messages. */
    private static final String ENTITY_TYPE = "OrderEntity";

    /** Fixed publish instant carried by the messages. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** The sample sku carried by the rebuilt order models. */
    private static final String SKU = "ABC";

    /** The resolved per-entity bulk limits passed to the ports. */
    private static final BulkLimits LIMITS = BulkLimits.of(100, 10_000, Map.of(), BulkSafety.OFF);

    /** The delete-all diagnostic label asserted in the not-carried message. */
    private static final String DELETE_ALL = "deleteAllById";

    /** Inbound mapper rebuilding the item list from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The save-all use case. */
    @Mock
    private InputPortSaveAll<UUID, OrderModel> saveAllPort;

    /** The update-all use case. */
    @Mock
    private InputPortUpdateAll<UUID, OrderModel> updateAllPort;

    /** The delete-all use case. */
    @Mock
    private InputPortDeleteAllById<UUID> deleteAllPort;

    @Test
    void shouldSaveAllAtomicallyWhenSaveAllCommandReceived() {

        final List<OrderModel> items = List.of(new OrderModel(null, SKU));
        final EventMessage message = message();
        given(mapper.toModels(message, OrderModel.class)).willReturn(items);
        given(saveAllPort.saveAll(BulkRequest.of(items, atomicStrategy()), LIMITS)).willReturn(allSucceeded());

        dispatcher(BulkDeliverySemantic.ATOMIC).onSaveAll(message);

        then(saveAllPort).should().saveAll(BulkRequest.of(items, atomicStrategy()), LIMITS);
    }

    @Test
    void shouldUpdateAllWhenUpdateAllCommandReceived() {

        final List<OrderModel> items = List.of(new OrderModel(UUID.randomUUID(), SKU));
        final EventMessage message = message();
        given(mapper.toModels(message, OrderModel.class)).willReturn(items);
        given(updateAllPort.updateAll(BulkRequest.of(items, atomicStrategy()), LIMITS)).willReturn(allSucceeded());

        dispatcher(BulkDeliverySemantic.ATOMIC).onUpdateAll(message);

        then(updateAllPort).should().updateAll(BulkRequest.of(items, atomicStrategy()), LIMITS);
    }

    @Test
    void shouldDeleteAllByParsedIdsWhenDeleteAllCommandReceived() {

        final UUID id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        final EventMessage message = message();
        given(mapper.toModels(message, String.class)).willReturn(List.of(id.toString()));
        given(deleteAllPort.deleteAllById(List.of(id), LIMITS)).willReturn(allSucceeded());

        dispatcher(BulkDeliverySemantic.ATOMIC).onDeleteAll(message);

        then(deleteAllPort).should().deleteAllById(List.of(id), LIMITS);
    }

    @Test
    void shouldThrowToDeadLetterWhenAtomicBatchHasFailures() {

        final List<OrderModel> items = List.of(new OrderModel(null, SKU));
        final EventMessage message = message();
        given(mapper.toModels(message, OrderModel.class)).willReturn(items);
        given(saveAllPort.saveAll(BulkRequest.of(items, atomicStrategy()), LIMITS)).willReturn(oneFailed());

        assertThatThrownBy(() -> dispatcher(BulkDeliverySemantic.ATOMIC).onSaveAll(message))
            .as("atomic failure routed to dead-letter queue")
            .isInstanceOf(BulkMessageException.class)
            .hasMessageContaining("saveAll");
    }

    @Test
    void shouldNotThrowWhenBestEffortBatchHasFailures() {

        final List<OrderModel> items = List.of(new OrderModel(null, SKU));
        final EventMessage message = message();
        given(mapper.toModels(message, OrderModel.class)).willReturn(items);
        given(saveAllPort.saveAll(BulkRequest.of(items, BulkStrategy.PARTIAL), LIMITS)).willReturn(oneFailed());

        dispatcher(BulkDeliverySemantic.BEST_EFFORT).onSaveAll(message);

        then(saveAllPort).should().saveAll(BulkRequest.of(items, BulkStrategy.PARTIAL), LIMITS);
    }

    @Test
    void shouldThrowWhenOperationNotCarried() {

        final BulkCommandDispatcher<UUID, OrderModel> saveOnly
            = new BulkCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString,
                new BulkPorts<>(saveAllPort, null, null), new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.ATOMIC));

        assertThatThrownBy(() -> saveOnly.onDeleteAll(message())).as("disabled bulk operation rejected")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(DELETE_ALL);
    }

    private BulkCommandDispatcher<UUID, OrderModel> dispatcher(final BulkDeliverySemantic semantic) {

        return new BulkCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString,
            new BulkPorts<>(saveAllPort, updateAllPort, deleteAllPort), new BulkDispatchPolicy(LIMITS, semantic));
    }

    private static BulkStrategy atomicStrategy() {

        return BulkStrategy.ALL_OR_NOTHING;
    }

    private static <T> BulkResult<T> allSucceeded() {

        return new BulkResult<>(List.of(), 1, 0, 1, null);
    }

    private static <T> BulkResult<T> oneFailed() {

        return new BulkResult<>(List.of(), 0, 1, 0, null);
    }

    private static EventMessage message() {

        return new EventMessage(EventType.UPDATED, ENTITY_TYPE, "", PAYLOAD, WHEN);
    }

    private record OrderModel(@Nullable UUID id, String sku) implements Identifiable<UUID> {

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return String.valueOf(id).compareTo(String.valueOf(other.getId()));
        }
    }
}
