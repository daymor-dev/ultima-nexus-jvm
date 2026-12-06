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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A crate loaded onto a {@link Pallet}, created under the pallet it goes on.
 *
 * <p>
 * {@code SUB_RESOURCE} serves {@code POST /pallets/{palletId}/crates}, which
 * takes the pallet from the path rather than the body, and the generated typed
 * client offers it as {@code saveUnderPallet(palletId, crate)}: the operation
 * belongs to the crate's client, the only one that knows the crate's request
 * and response shapes, though its path is the pallet's.
 * </p>
 *
 * <p>
 * The crate is served without a DTO layer, so its persistence entity is the body
 * and the pallet crosses the wire as an id reference rather than as the pallet
 * row: {@code POST /crates} and {@code PUT /crates/{id}} name it as
 * {@code "pallet": {"id": "..."}}, a patch swaps it the same way, and a read
 * renders that reference without loading the pallet.
 * </p>
 *
 * <p>
 * {@code sealNumber} was added after the {@code crate} table was created: the
 * migration lock keeps {@code V065__create_crate.sql} exactly as it was applied
 * and the generator adds the nullable column in a script of its own.
 * </p>
 *
 * {@snippet :
 *
 * CrateEntity crate = crateClient.saveUnderPallet(palletId, CrateEntity.builder().label("CRT-1").build());
 * }
 *
 * @param  id         The unique identifier.
 * @param  label      The crate's label.
 * @param  pallet     The pallet the crate is loaded onto.
 * @param  sealNumber The number of the seal closing the crate, if sealed.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateClient(service = "crate")
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Crate(@Nullable UUID id, String label, @Relationship(type = RelationshipType.MANY_TO_ONE, generate = {
    RelationshipFeature.FIND, RelationshipFeature.SUB_RESOURCE
    }) @Nullable Pallet pallet, @Nullable String sealNumber){
}
