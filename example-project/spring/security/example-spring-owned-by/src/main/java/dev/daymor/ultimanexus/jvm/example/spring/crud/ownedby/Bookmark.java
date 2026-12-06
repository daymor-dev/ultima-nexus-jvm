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

import dev.daymor.ultimanexus.jvm.annotation.Cached;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Bookmark entity showcasing row ownership on the Spring Data JDBC store.
 *
 * <p>
 * The declaration is the one {@link Note} carries, and it means the same thing
 * here: {@link PersistJdbc} changes how the rows are stored, not whose they are.
 * Every lookup, list, count and aggregate returns only the caller's bookmarks
 * plus the shared ones; replacing or deleting a bookmark the caller may not
 * change answers {@code 404} exactly as an absent id does; and a create naming
 * another subject as owner is refused with {@code 403}.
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
 * <p>
 * It is {@code @Cached} with the service tier on. The rows differ by caller, so the cache is never asked who may read
 * a row: the service asks the Spring Data JDBC adapter, which applies the owner scope, on every read, and serves only
 * the bookmark's payload from the cache. A bookmark the owner has just read is still {@code 404} to another subject,
 * and one that stops being readable stops being served on the next read. The replies carry a {@code private}
 * {@code Cache-Control} header.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/bookmarks {"title":"Spring Data JDBC reference"}
 * // -> stored with the caller as owner, visible to nobody else
 * }
 *
 * @param  id        The unique identifier.
 * @param  title     The bookmark title (non-nullable).
 * @param  owner     The subject the bookmark belongs to; {@code null} means shared.
 * @param  published Whether the owner shows the row to every other subject, read-only; {@code null} means not.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN", publishedProperty = "published")
@Cached
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Bookmark(@Nullable UUID id, String title, @Nullable String owner, @Nullable Boolean published) {

}
