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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Journal entity showcasing the audit trail of an owned entity.
 *
 * <p>
 * Two rules guard the trail, and they answer different questions. {@code @History(readRoles = "USER")} says
 * which role reads how a journal was edited: a {@code VIEWER} may read the journals the role matrix admits but
 * not their history. {@link OwnedBy} says whose rows the caller may reach, and the trail follows it: a
 * {@code USER} reads the history of their own journals and of none another subject owns.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/journals/{id}/history answers 200 for the owner, 404 for another USER, 403 for a VIEWER
 * }
 *
 * @param  id    The unique identifier.
 * @param  text  The journal body (non-nullable).
 * @param  owner The subject the journal belongs to.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.UPDATE_BY_ID,
    CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Queryable(filterable = true)
@Secured(readRoles = {
    "USER", "VIEWER"
}, writeRoles = "USER")
@OwnedBy("owner")
@Events
@History(readRoles = "USER")
public record Journal(@Nullable UUID id, String text, @Nullable String owner) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
