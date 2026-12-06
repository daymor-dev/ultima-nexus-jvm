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
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * One BookmarkNote owned through its {@link Bookmark}, on the Spring Data JDBC store.
 *
 * <p>
 * The declaration is the one {@link ReminderStep} carries and it means the same
 * thing here: {@link PersistJdbc} changes how the rows are stored, not whose they
 * are. A subject reads a row when they may read its {@link Bookmark} — their own,
 * or one its owner published — and adds, changes or removes one only on a
 * {@link Bookmark} that is theirs. The adapter decides that in the statement itself, by the
 * parent's own owner condition, so knowing a Bookmark's identifier is not enough to list,
 * add to or delete what hangs off it.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/bookmark-notes {"text":"Buy milk","bookmark":{"id":"<bobsBookmark>"}} as alice
 * // -> 404, and Bob's bookmark gains nothing
 * }
 *
 * @param  id       The unique identifier.
 * @param  text     The text (non-nullable).
 * @param  bookmark The bookmark the row belongs to.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@OwnedThrough("bookmark")
public record BookmarkNote(
    @Nullable UUID id, String text, @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Bookmark bookmark) {

}
