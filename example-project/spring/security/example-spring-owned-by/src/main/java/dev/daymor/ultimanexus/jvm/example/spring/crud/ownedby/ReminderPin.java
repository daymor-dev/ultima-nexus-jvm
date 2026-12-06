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

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A ReminderPin that points at a Reminder, on the JPA store.
 *
 * <p>
 * The pin is the caller's own, and {@link OwnedBy} decides that. What it points
 * at is a different question: a Reminder belongs to somebody else, and storing a reference to it is
 * only allowed for a row the caller may read. A subject can point at their own reminder
 * or at one its owner published, and at nobody's private one: the request is answered
 * {@code 404}, as for a reminder that does not exist, so naming a private row's identifier
 * neither attaches it nor confirms it exists.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/reminder-pins {"note":"Look at this","reminder":{"id":"<bobsPrivateReminder>"}} as alice
 * // -> 404, and nothing is stored
 * }
 *
 * @param  id       The unique identifier.
 * @param  note     The note (non-nullable).
 * @param  owner    The subject the pin belongs to.
 * @param  reminder The reminder the pin points at.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@Builder(toBuilder = true)
@GenerateDto
@GenerateStack
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy("owner")
public record ReminderPin(
    @Nullable UUID id, String note, @Nullable String owner,
    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Reminder reminder) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
