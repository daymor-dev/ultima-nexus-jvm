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

package dev.daymor.ultimanexus.jvm.example.spring.transport.grpc;

import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A personal memo whose rows belong to the caller who wrote them, over gRPC.
 *
 * <p>
 * {@code @OwnedBy} holds over gRPC exactly as over REST: every caller holds
 * the same {@code USER} role, yet each reads, changes and removes only the
 * memos they own. Another caller's memo answers {@code NOT_FOUND}, and a
 * create naming somebody else as owner answers {@code PERMISSION_DENIED}. A
 * create leaving the owner unset files the memo as the caller's own.
 * </p>
 *
 * {@snippet :
 *
 * CreateMemoRequest.Builder create = CreateMemoRequest.newBuilder();
 * create.getEntityBuilder().setText("Call the carrier");
 * String id = memos.createMemo(create.build()).getEntity().getId(); // owned by the caller
 * }
 *
 * @param  id    the identifier, assigned on save.
 * @param  text  the memo's text.
 * @param  owner the subject owning the memo, stamped from the caller when unset.
 * @author       Malcolm Rozé
 * @see          Invoice
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@PersistJpa
@ExposeGrpc
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy("owner")
@GenerateTests
@Builder(toBuilder = true)
public record Memo(@Nullable UUID id, String text, @Nullable String owner) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
