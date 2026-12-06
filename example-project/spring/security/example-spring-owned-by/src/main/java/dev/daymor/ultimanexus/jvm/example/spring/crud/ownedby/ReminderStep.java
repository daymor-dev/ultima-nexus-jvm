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
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedThrough;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * One step of a {@link Reminder}, owned through it, on the JPA store.
 *
 * <p>
 * A step has no owner of its own: {@link OwnedThrough} makes it follow the
 * reminder it belongs to. A subject reads a step when they may read its
 * reminder — their own, or one its owner published — and changes, adds or
 * removes one only when the reminder is theirs. Knowing a reminder's identifier
 * is therefore not enough to list, add to or delete its steps.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/reminder-steps {"text":"Buy milk","reminder":{"id":"<bobsReminder>"}} as alice
 * // -> 404, and Bob's reminder gains no step
 * }
 *
 * @param  id       The unique identifier.
 * @param  text     The step text (non-nullable).
 * @param  position The place of the step in its reminder, from {@code 0}: the framework sets it from the
 *                  step's index in {@code POST /api/reminders/with-steps} and lists the steps in that order.
 * @param  reminder The reminder the step belongs to.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack
@GenerateDto
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@OwnedThrough("reminder")
public record ReminderStep(
    @Nullable UUID id, String text, @Nullable Integer position,

    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = {
        RelationshipFeature.FIND, RelationshipFeature.SUB_RESOURCE
    }) @Nullable Reminder reminder) implements Identifiable<UUID>{

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
