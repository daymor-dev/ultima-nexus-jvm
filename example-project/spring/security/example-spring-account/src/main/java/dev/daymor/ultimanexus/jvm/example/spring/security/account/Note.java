/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.security.account;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A note that belongs to the account that wrote it.
 *
 * <p>
 * The only application code of the example. {@code @OwnedBy} makes the generated routes show each account its own
 * notes and nobody else's, and deleting the account deletes the notes it owns without any code here. The list route
 * is narrowed to the caller's notes although the entity declares no {@code @Queryable}: an owned entity that serves a
 * list always has it read through the owner predicate.
 * </p>
 *
 * {@snippet :
 *
 * Note note = new Note(null, "buy milk", null);
 * }
 *
 * @param  id    the identifier, assigned on save.
 * @param  text  the text of the note.
 * @param  owner the account that owns the note, set from the caller and never from the body.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy("owner")
public record Note(@Nullable UUID id, String text, @Nullable String owner) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
