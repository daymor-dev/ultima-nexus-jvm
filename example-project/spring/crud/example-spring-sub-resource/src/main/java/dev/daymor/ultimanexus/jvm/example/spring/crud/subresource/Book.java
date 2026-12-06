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

package dev.daymor.ultimanexus.jvm.example.spring.crud.subresource;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * The child reached under its shelf.
 *
 * <p>
 * The pairing this example exists for: {@link RelationshipFeature#SUB_RESOURCE}
 * on a {@code MANY_TO_ONE} whose owner also generates a DTO topology. The
 * emitted {@code ShelfBookSubResourceController} must resolve its request body
 * and its ordering type through that topology — the generated request record
 * has no builder to copy through, and it carries the parent as
 * {@link Shelf} rather than as the parent's persistence entity.
 * </p>
 *
 * <p>
 * Its HAL representation advertises the shelf as {@code _links.shelf}, pointing
 * at the path {@link Shelf} declares — {@code /shelves/{id}}, not the derived
 * {@code /shelfs/{id}} — so following the link reaches the shelf.
 * </p>
 *
 * <p>
 * It also owns a many-to-many to {@link Genre}, whose inverse side declares its
 * own reads: {@code GET /genres/{id}/books} is served from here, through the
 * join table this side holds.
 * </p>
 *
 * {@snippet :
 *
 * Book book = new Book(null, "Dune", null, null);
 * }
 *
 * @param  id     The unique identifier.
 * @param  title  The book title.
 * @param  shelf  The shelf the book sits on.
 * @param  genres The genres the book is filed under.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto
@GenerateStack
@Queryable(filterable = true, count = true, hateoas = true)
@ExposeRest
@GenerateTests
public record Book(
    @Nullable UUID id, @NotBlank String title,

    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = {
        RelationshipFeature.FIND, RelationshipFeature.SUB_RESOURCE
    }) @Nullable Shelf shelf,

    @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Genre> genres){
}
