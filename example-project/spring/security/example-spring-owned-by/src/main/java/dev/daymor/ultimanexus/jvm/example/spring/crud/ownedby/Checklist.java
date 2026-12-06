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

import dev.daymor.ultimanexus.jvm.annotation.CacheTier;
import dev.daymor.ultimanexus.jvm.annotation.Cached;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Checklist entity showcasing row ownership on the jOOQ store.
 *
 * <p>
 * The declaration is the one {@link Note} carries, and it means the same thing
 * here: {@link PersistJooq} changes how the rows are stored, not whose they are.
 * The generated adapter joins the owner condition to every statement it runs —
 * the lookup, the list, the count and the aggregate — and checks the row is the
 * caller's to change before an update, a delete, or the upsert a create
 * performs, so another subject's checklist can be neither read nor overwritten
 * by guessing its id.
 * </p>
 *
 * <p>
 * {@code published} is the owner's switch for showing a row to every other
 * signed-in subject: they can list and read it, and nothing more — replacing or
 * deleting it still answers {@code 404}, as for an absent id. It is nullable
 * because a column added after the table was created must be, and an absent
 * value reads as not published.
 * </p>
 *
 * {@snippet :
 *
 * // PUT /api/checklists/{bobsId} {"title":"Taken over"} as alice
 * // -> 404, and Bob's checklist is unchanged
 * }
 *
 * @param  id        The unique identifier.
 * @param  title     The checklist title (non-nullable).
 * @param  owner     The subject the checklist belongs to; {@code null} means shared.
 * @param  published Whether the owner shows the row to every other subject, read-only; {@code null} means not.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJooq
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN", publishedProperty = "published")
// The rows differ by caller, so the service tier stays off: a service cache sits above the owner scope and would
// serve one caller's row to another. What remains caches nothing shared: replies carry a private Cache-Control.
@Cached(service = CacheTier.OFF)
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Checklist(@Nullable UUID id, String title, @Nullable String owner, @Nullable Boolean published) {

}
