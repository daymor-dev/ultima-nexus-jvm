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

import java.util.Set;
import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.CacheTier;
import dev.daymor.ultimanexus.jvm.annotation.Cached;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reminder entity showcasing row ownership on bulk writes.
 *
 * <p>
 * {@link Bulk} lets one request create, replace, patch or delete many rows — by
 * listing them, or by a filter. {@link OwnedBy} narrows every one of those rows
 * exactly as it narrows a single write: a bulk create is stamped with the caller as
 * owner, and a bulk update, patch or delete naming a row the caller may not change
 * is refused as a whole, writing nothing. A filtered write only ever reaches the
 * caller's own rows, plus the shared ones for {@code ADMIN}.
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
 * {@code CREATE_WITH_CHILDREN} on {@code steps} lets a reminder be created with its
 * steps in one request, {@code POST /api/reminders/with-steps}. Each step goes
 * through the same use case a single step create does, so the steps are the
 * caller's through the reminder being created, and a step refused for any
 * reason refuses the whole request and stores no reminder. The steps are an ordered
 * list: {@code orderBy = "position"} makes the framework store each step with its
 * index in the request and list a reminder's steps in that order.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/reminders/with-steps {"reminder":{"title":"Trip"},"steps":[{"text":"Pack"},{"text":"Lock up"}]}
 * // -> 201, the reminder owned by the caller and both steps, in the order sent
 *
 * // POST /api/reminders/bulk {"items":[{"title":"Water plants"},{"title":"Call Bob"}]}
 * // -> both reminders are owned by the caller
 * }
 *
 * @param  id        The unique identifier.
 * @param  title     The reminder text (non-nullable).
 * @param  owner     The subject the reminder belongs to; {@code null} means shared.
 * @param  published Whether the owner shows the row to every other subject, read-only; {@code null} means not.
 * @param  steps     The steps of the reminder, created together with it through {@code POST /api/reminders/with-steps}.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Queryable(filterable = true)
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.PATCH_ALL, BulkOperation.DELETE_ALL_BY_ID,
    BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED
})
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN", publishedProperty = "published")
// The rows differ by caller, so the service tier stays off: a service cache sits above the owner scope and would
// serve one caller's row to another. What remains caches nothing shared: replies carry a private Cache-Control.
@Cached(service = CacheTier.OFF)
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Reminder(
    @Nullable UUID id, String title, @Nullable String owner, @Nullable Boolean published,

    @Relationship(
        type = RelationshipType.ONE_TO_MANY,
        mappedBy = "reminder",
        orderBy = "position",
        generate = RelationshipFeature.CREATE_WITH_CHILDREN)
    @Nullable Set<ReminderStep> steps) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
