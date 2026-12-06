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
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchBinding;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortRestoreById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link MessageCommandDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class MessageCommandDispatcherTest {

    /** The message the refusing patch check fails with. */
    private static final String REFUSED = "patch refused";

    /** Serialized payload carried by the inbound messages. */
    private static final String PAYLOAD = "serialized-payload";

    /** Entity-type routing discriminator carried by the messages. */
    private static final String ENTITY_TYPE = "OrderEntity";

    /** Fixed publish instant carried by the messages. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** Sample tenant carried by the tenant-bearing message. */
    private static final String TENANT = "acme";

    /** The id the update / delete messages target. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** The sample sku carried by the rebuilt order models. */
    private static final String SKU = "ABC";

    /** Inbound mapper rebuilding the model from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The save use case. */
    @Mock
    private InputPortSave<UUID, OrderModel> savePort;

    /** The update use case. */
    @Mock
    private InputPortUpdateById<UUID, OrderModel> updatePort;

    /** The delete use case. */
    @Mock
    private InputPortDeleteById<UUID, OrderModel> deletePort;

    /** The restore use case. */
    @Mock
    private InputPortRestoreById<UUID, OrderModel> restorePort;

    /** The patch use case. */
    @Mock
    private InputPortApplyPatchById<UUID, OrderModel> patchPort;

    /** The checks a command passes before it writes. */
    @Mock
    private CommandWriteCheck<OrderModel> writeChecks;

    /** The per-entity patch applier. */
    @Mock
    private PatchApplier<OrderModel> patchApplier;

    @Test
    void shouldSaveWhenSaveCommandReceived() {

        final OrderModel model = new OrderModel(null, SKU);
        final EventMessage message = message(EventType.CREATED, "");
        given(mapper.toModel(message, OrderModel.class)).willReturn(model);

        dispatcher().onSave(message);

        then(savePort).should().save(model);
    }

    @Test
    void shouldUpdateByParsedIdWhenUpdateCommandReceived() {

        final OrderModel model = new OrderModel(ID, SKU);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, OrderModel.class)).willReturn(model);

        dispatcher().onUpdate(message);

        then(updatePort).should().updateById(ID, model);
    }

    @Test
    void shouldDeleteByParsedIdWhenDeleteCommandReceived() {

        final EventMessage message = message(EventType.DELETED, ID.toString());

        dispatcher().onDelete(message);

        then(deletePort).should().deleteById(ID);
    }

    @Test
    void shouldRestoreByParsedIdWhenRestoreCommandReceived() {

        final EventMessage message = message(EventType.UPDATED, ID.toString());

        dispatcher().onRestore(message);

        then(restorePort).should().restoreById(ID);
    }

    @Test
    void shouldPatchByParsedIdWhenPatchCommandReceived() {

        final OrderModel partial = new OrderModel(ID, SKU);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, OrderModel.class)).willReturn(partial);

        dispatcher().onPatch(message);

        then(patchPort).should().applyPatchById(ID, MergeDtoPatch.of(partial), patchApplier);
    }

    @Test
    void shouldThrowWhenOperationNotCarried() {

        final MessageCommandDispatcher<UUID, OrderModel> saveOnly = new MessageCommandDispatcher<>(mapper,
            OrderModel.class, UUID::fromString, new WritePorts<>(savePort, null, null, null, null));

        assertThatThrownBy(() -> saveOnly.onDelete(message(EventType.DELETED, ID.toString())))
            .as("disabled operation rejected")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("delete");
    }

    @Test
    void shouldThrowWhenRestoreNotCarried() {

        final MessageCommandDispatcher<UUID, OrderModel> saveOnly = new MessageCommandDispatcher<>(mapper,
            OrderModel.class, UUID::fromString, new WritePorts<>(savePort, null, null, null, null));

        assertThatThrownBy(() -> saveOnly.onRestore(message(EventType.UPDATED, ID.toString())))
            .as("disabled restore rejected")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("restore");
    }

    @Test
    void shouldCheckPatchAsPatchNotAsReplacement() {

        final OrderModel partial = new OrderModel(ID, SKU);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, OrderModel.class)).willReturn(partial);

        patchDispatcher().onPatch(message);

        then(writeChecks).should().checkPatch(partial);
        then(writeChecks).should(never()).checkReplace(any());
        then(patchPort).should().applyPatchById(ID, MergeDtoPatch.of(partial), patchApplier);
    }

    @Test
    void shouldWriteNothingWhenThePatchCheckRefusesThePatch() {

        final OrderModel partial = new OrderModel(ID, SKU);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, OrderModel.class)).willReturn(partial);

        willThrow(new IllegalStateException(REFUSED)).given(writeChecks).checkPatch(partial);
        final MessageCommandDispatcher<UUID, OrderModel> dispatcher = patchDispatcher();

        assertThatThrownBy(() -> dispatcher.onPatch(message)).isInstanceOf(IllegalStateException.class)
            .hasMessage(REFUSED);
        then(patchPort).shouldHaveNoInteractions();
    }

    @Test
    void shouldHandThePatchApplierTheBodyTypeItMergesFromWhenItDiffersFromTheModel() {

        final EventMessage message = message(EventType.UPDATED, ID.toString());
        final OrderPatchBody body = new OrderPatchBody(SKU);
        given(mapper.toModel(message, OrderModel.class)).willReturn(new OrderModel(ID, SKU));
        given(mapper.toModel(message, OrderPatchBody.class)).willReturn(body);

        new MessageCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString,
            new WritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort),
            new PatchBinding<>(patchApplier, OrderPatchBody.class), InboundTenantBinder.noop(),
            CommandWriteCheck.none()).onPatch(message);

        then(patchPort).should().applyPatchById(ID, MergeDtoPatch.of(body), patchApplier);
    }

    @Test
    void shouldThrowWhenPatchNotCarried() {

        final MessageCommandDispatcher<UUID, OrderModel> saveOnly = new MessageCommandDispatcher<>(mapper,
            OrderModel.class, UUID::fromString, new WritePorts<>(savePort, null, null, null, null));

        assertThatThrownBy(() -> saveOnly.onPatch(message(EventType.UPDATED, ID.toString())))
            .as("disabled patch rejected")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("patch");
    }

    @Test
    void shouldBindMessageTenantForTheCommandDurationAndClearAfter() {

        final OrderModel model = new OrderModel(null, SKU);
        final EventMessage message = tenantMessage();
        given(mapper.toModel(message, OrderModel.class)).willReturn(model);
        final RecordingTenantBinder binder = new RecordingTenantBinder();

        new MessageCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString,
            new WritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort), null, binder,
            CommandWriteCheck.none()).onSave(message);

        assertThat(binder.bound).as("the message tenant is bound for the command").containsExactly(TENANT);
        assertThat(binder.cleared).as("the binding is cleared after the command").isTrue();
    }

    private MessageCommandDispatcher<UUID, OrderModel> dispatcher() {

        final Function<String, UUID> idParser = UUID::fromString;
        return new MessageCommandDispatcher<>(mapper, OrderModel.class, idParser,
            new WritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort),
            new PatchBinding<>(patchApplier, OrderModel.class), InboundTenantBinder.noop(), CommandWriteCheck.none());
    }

    private MessageCommandDispatcher<UUID, OrderModel> patchDispatcher() {

        return new MessageCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString,
            new WritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort),
            new PatchBinding<>(patchApplier, OrderModel.class), InboundTenantBinder.noop(), writeChecks);
    }

    private static EventMessage message(final EventType type, final String entityId) {

        return new EventMessage(type, ENTITY_TYPE, entityId, PAYLOAD, WHEN);
    }

    private static EventMessage tenantMessage() {

        return new EventMessage(EventType.CREATED, ENTITY_TYPE, "", PAYLOAD, WHEN, TENANT);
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
     * A request body distinct from the model, as a unified DTO is.
     *
     * @param sku the sku carried.
     */
    private record OrderPatchBody(String sku) {}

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
