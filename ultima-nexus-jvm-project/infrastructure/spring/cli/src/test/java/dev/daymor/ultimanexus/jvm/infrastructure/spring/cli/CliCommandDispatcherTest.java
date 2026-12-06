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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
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
 * Unit tests for {@link CliCommandDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class CliCommandDispatcherTest {

    /** The message the refusing patch check fails with. */
    private static final String REFUSED = "patch refused";

    /** The JSON body carried by the command-line commands. */
    private static final String BODY = "{\"sku\":\"ABC\"}";

    /** Sample tenant passed on the command line. */
    private static final String TENANT = "acme";

    /** The id the update / delete commands target. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** The sample sku carried by the deserialized order models. */
    private static final String SKU = "ABC";

    /** Serializer rebuilding the model from the JSON body. */
    @Mock
    private BaseSerializer<String> serializer;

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
        given(serializer.deserialize(BODY, OrderModel.class)).willReturn(model);

        dispatcher().onSave(BODY, null);

        then(savePort).should().save(model);
    }

    @Test
    void shouldUpdateByParsedIdWhenUpdateCommandReceived() {

        final OrderModel model = new OrderModel(ID, SKU);
        given(serializer.deserialize(BODY, OrderModel.class)).willReturn(model);

        dispatcher().onUpdate(ID.toString(), BODY, null);

        then(updatePort).should().updateById(ID, model);
    }

    @Test
    void shouldDeleteByParsedIdWhenDeleteCommandReceived() {

        dispatcher().onDelete(ID.toString(), null);

        then(deletePort).should().deleteById(ID);
    }

    @Test
    void shouldRestoreByParsedIdWhenRestoreCommandReceived() {

        dispatcher().onRestore(ID.toString(), null);

        then(restorePort).should().restoreById(ID);
    }

    @Test
    void shouldPatchByParsedIdWhenPatchCommandReceived() {

        final OrderModel partial = new OrderModel(ID, SKU);
        given(serializer.deserialize(BODY, OrderModel.class)).willReturn(partial);

        dispatcher().onPatch(ID.toString(), BODY, null);

        then(patchPort).should().applyPatchById(ID, MergeDtoPatch.of(partial), patchApplier);
    }

    @Test
    void shouldCheckPatchAsPatchNotAsReplacement() {

        final OrderModel partial = new OrderModel(ID, SKU);
        given(serializer.deserialize(BODY, OrderModel.class)).willReturn(partial);

        patchDispatcher().onPatch(ID.toString(), BODY, null);

        then(writeChecks).should().checkPatch(partial);
        then(writeChecks).should(never()).checkReplace(any());
        then(patchPort).should().applyPatchById(ID, MergeDtoPatch.of(partial), patchApplier);
    }

    @Test
    void shouldWriteNothingWhenThePatchCheckRefusesThePatch() {

        final OrderModel partial = new OrderModel(ID, SKU);
        given(serializer.deserialize(BODY, OrderModel.class)).willReturn(partial);

        willThrow(new IllegalStateException(REFUSED)).given(writeChecks).checkPatch(partial);
        final CliCommandDispatcher<UUID, OrderModel> dispatcher = patchDispatcher();

        assertThatThrownBy(() -> dispatcher.onPatch(ID.toString(), BODY, null))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage(REFUSED);
        then(patchPort).shouldHaveNoInteractions();
    }

    @Test
    void shouldHandThePatchApplierTheBodyTypeItMergesFromWhenItDiffersFromTheModel() {

        final OrderModel model = new OrderModel(ID, SKU);
        final OrderPatchBody body = new OrderPatchBody(SKU);
        given(serializer.deserialize(BODY, OrderModel.class)).willReturn(model);
        given(serializer.deserialize(BODY, OrderPatchBody.class)).willReturn(body);

        new CliCommandDispatcher<>(serializer, OrderModel.class, UUID::fromString,
            new CliWritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort),
            new PatchBinding<>(patchApplier, OrderPatchBody.class), InboundTenantBinder.noop(),
            CommandWriteCheck.none()).onPatch(ID.toString(), BODY, null);

        then(patchPort).should().applyPatchById(ID, MergeDtoPatch.of(body), patchApplier);
    }

    @Test
    void shouldThrowWhenOperationNotCarried() {

        final CliCommandDispatcher<UUID, OrderModel> saveOnly = new CliCommandDispatcher<>(serializer, OrderModel.class,
            UUID::fromString, new CliWritePorts<>(savePort, null, null, null, null));

        assertThatThrownBy(() -> saveOnly.onDelete(ID.toString(), null)).as("disabled operation rejected")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("delete");
    }

    @Test
    void shouldThrowWhenBodyDeserializesToNull() {

        given(serializer.deserialize(BODY, OrderModel.class)).willReturn(null);

        assertThatThrownBy(() -> dispatcher().onSave(BODY, null)).as("null-deserialized body rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("OrderModel");
    }

    @Test
    void shouldBindTenantForTheCommandDurationAndClearAfter() {

        final OrderModel model = new OrderModel(null, SKU);
        given(serializer.deserialize(BODY, OrderModel.class)).willReturn(model);
        final RecordingTenantBinder binder = new RecordingTenantBinder();

        new CliCommandDispatcher<>(serializer, OrderModel.class, UUID::fromString,
            new CliWritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort), null, binder,
            CommandWriteCheck.none()).onSave(BODY, TENANT);

        assertThat(binder.bound).as("the tenant is bound for the command").containsExactly(TENANT);
        assertThat(binder.cleared).as("the binding is cleared after the command").isTrue();
    }

    private CliCommandDispatcher<UUID, OrderModel> patchDispatcher() {

        return new CliCommandDispatcher<>(serializer, OrderModel.class, UUID::fromString,
            new CliWritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort),
            new PatchBinding<>(patchApplier, OrderModel.class), InboundTenantBinder.noop(), writeChecks);
    }

    private CliCommandDispatcher<UUID, OrderModel> dispatcher() {

        return new CliCommandDispatcher<>(serializer, OrderModel.class, UUID::fromString,
            new CliWritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort),
            new PatchBinding<>(patchApplier, OrderModel.class), InboundTenantBinder.noop(), CommandWriteCheck.none());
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
