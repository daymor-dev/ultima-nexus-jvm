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

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedThrough;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * One ChecklistItem owned through its {@link Checklist}, on the jOOQ store.
 *
 * <p>
 * The declaration is the one {@link ReminderStep} carries and it means the same
 * thing here: {@link PersistJooq} changes how the rows are stored, not whose they
 * are. A subject reads a row when they may read its {@link Checklist} — their own,
 * or one its owner published — and adds, changes or removes one only on a
 * {@link Checklist} that is theirs. The adapter decides that in the statement itself, by the
 * parent's own owner condition, so knowing a Checklist's identifier is not enough to list,
 * add to or delete what hangs off it.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/checklist-items {"text":"Buy milk","checklist":{"id":"<bobsChecklist>"}} as alice
 * // -> 404, and Bob's checklist gains nothing
 * }
 *
 * @param  id        The unique identifier.
 * @param  text      The text (non-nullable).
 * @param  checklist The checklist the row belongs to.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJooq
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@OwnedThrough("checklist")
public record ChecklistItem(
    @Nullable UUID id, String text, @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Checklist checklist) {

}
