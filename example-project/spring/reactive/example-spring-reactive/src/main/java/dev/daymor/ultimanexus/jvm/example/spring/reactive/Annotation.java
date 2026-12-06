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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.ReadGrant;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A note a courier keeps against a shipment, showing row ownership on the
 * reactive stack.
 *
 * <p>
 * {@link Secured} decides who may reach the endpoint; {@link OwnedBy} decides
 * whose rows they see once they are through it. Without the second, every
 * caller holding {@code COURIER} reads and deletes every other courier's
 * annotations — the role matches and nothing narrows the rows.
 * </p>
 *
 * <p>
 * The owner is a scalar column rather than a relationship, because R2DBC emits
 * no joins: the narrowing has to land on a column of this table. An owner
 * reached through a relationship ({@code @OwnedBy("account.username")}) is
 * refused at compile time on this stack rather than accepted and never applied.
 * </p>
 *
 * <p>
 * {@code owner} is nullable, so an annotation with no owner is shared —
 * readable by every caller the role matrix admits and writable only by
 * {@code DISPATCHER}. That is what lets one table hold both a curated common
 * set and each courier's own notes.
 * </p>
 *
 * <p>
 * {@code published} lets a courier show one of their own annotations to every
 * other signed-in courier. Others read it through the same narrowed queries;
 * replacing or deleting it stays with the owner.
 * </p>
 *
 * <p>
 * The same entity is also written from broker messages, which carry no signed-in
 * user: the consumers act as the configured messaging principal, so a message
 * files and changes only that principal's own rows.
 * </p>
 *
 * {@snippet :
 *
 * Annotation mine = new Annotation(null, "Left with neighbour", "courier-7");
 *
 * Annotation shared = new Annotation(null, "Depot closed Monday", null);
 * }
 *
 * @param  id        The unique identifier.
 * @param  note      The annotation body (non-nullable).
 * @param  owner     The subject the annotation belongs to; {@code null} means
 *                   shared.
 * @param  published Whether the owner shows the annotation to every other
 *                   courier, read-only; {@code null} means not.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@ExposeReactiveMessaging
@PersistR2dbc
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.PATCH_ALL, BulkOperation.DELETE_ALL_BY_ID
})
@Queryable(filterable = true, projections = AnnotationSummary.class)
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy(
    value = "owner",
    sharedRoles = "DISPATCHER",
    publishedProperty = "published",
    readableVia = @ReadGrant(
        entity = AnnotationShare.class,
        targetProperty = "annotation",
        subjectProperty = "invitee",
        whenProperty = "status",
        whenValues = "ACCEPTED",
        previewValues = "INVITED",
        previewFields = "note"))
@GenerateTests
public record Annotation(
    @Nullable UUID id, @NotBlank String note, @Nullable String owner, @Nullable Boolean published) {

    /**
     * Rewrites the note — a self-mutation, also driven by a broker message that acts as the configured principal.
     *
     * @param  newNote The replacement note.
     * @return         An annotation carrying {@code newNote}.
     */
    @Action
    public Annotation amend(final String newNote) {

        return new Annotation(id, newNote, owner, published);
    }
}
