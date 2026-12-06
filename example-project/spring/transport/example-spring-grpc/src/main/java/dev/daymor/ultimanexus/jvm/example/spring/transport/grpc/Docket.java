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

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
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
 * A docket filed under a reference, whose rows belong to the caller who filed them, over gRPC.
 *
 * <p>
 * {@code @BusinessKey} publishes a second way of naming one docket: {@code GetDocketByBusinessKey} takes the
 * {@code reference} and answers the docket. It is confined exactly as the lookup by id is. Every caller holds the same
 * {@code USER} role, yet a docket another subject filed answers {@code NOT_FOUND} to its reference, the answer an
 * absent reference gets, so the reference of a hidden docket is never confirmed.
 * </p>
 *
 * {@snippet :
 *
 * GetDocketByBusinessKeyRequest lookup = GetDocketByBusinessKeyRequest.newBuilder().setReference("DK-1").build();
 *
 * String id = dockets.getDocketByBusinessKey(lookup).getEntity().getId();
 * }
 *
 * @param  id        the identifier, assigned on save.
 * @param  reference the reference the docket is filed under, unique across every docket.
 * @param  text      the docket's text.
 * @param  owner     the subject owning the docket, stamped from the caller when unset.
 * @author           Malcolm Rozé
 * @see              Memo
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@PersistJpa
@ExposeGrpc
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy("owner")
@GenerateTests
@Builder(toBuilder = true)
public record Docket(@Nullable UUID id, @BusinessKey String reference, String text, @Nullable String owner)
    implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
