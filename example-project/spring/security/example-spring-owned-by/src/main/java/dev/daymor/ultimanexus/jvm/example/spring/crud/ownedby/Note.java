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
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Note entity showcasing row-level ownership in isolation.
 *
 * <p>
 * {@link Secured} says which role may reach the endpoint; {@link OwnedBy} says
 * whose rows the caller may see. Without the second, every caller holding
 * {@code USER} reads and deletes every other caller's notes — the role matches
 * and nothing narrows the rows.
 * </p>
 *
 * <p>
 * {@code owner} is nullable, so a note with no owner is shared: readable by
 * everyone the role matrix admits and writable only by {@code ADMIN}. That is
 * what lets one table hold both a curated common set and each caller's own
 * notes, rather than needing two tables for one concept.
 * </p>
 *
 * {@snippet :
 *
 * Note mine = new Note(null, "Buy milk", "alice");
 *
 * Note shared = new Note(null, "Office closed Monday", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  text  The note body (non-nullable).
 * @param  owner The subject the note belongs to; {@code null} means shared.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Queryable(filterable = true, projections = NoteSummary.class)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Note(@Nullable UUID id, String text, @Nullable String owner) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
