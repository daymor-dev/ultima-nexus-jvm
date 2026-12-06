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
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * The parent a book is reached under.
 *
 * <p>
 * Generates a DTO topology, so its own boundary types are records distinct
 * from the persistence entity — which is what makes it a parent whose
 * reference a child's request record carries by source type rather than by
 * entity type.
 * </p>
 *
 * <p>
 * It declares its own path, {@code /shelves}, in place of the one derived
 * from its name. Every URL that reaches it follows that declaration: its own
 * endpoints, the book sub-resource beneath it, and the {@code _links.shelf}
 * a book advertises.
 * </p>
 *
 * <p>
 * Its books are declared here as the inverse side and read from here —
 * {@code GET /shelves/{id}/books} and its {@code /count} — although the key
 * lives on the book's row. The book's stack serves both, since only it can
 * correlate by that key.
 * </p>
 *
 * <p>
 * A shelf can also be stored together with its books in one request:
 * {@code CREATE_WITH_CHILDREN} on the same collection generates
 * {@code POST /shelves/with-books}. The books are written in the order sent,
 * under the shelf being created, and one refused book - a blank title, say -
 * refuses the whole request and stores nothing.
 * </p>
 *
 * {@snippet :
 *
 * Shelf shelf = new Shelf(null, "Reference", null);
 *
 * // POST /api/shelves/with-books {"shelf":{"name":"Reference"},"books":[{"title":"Dune"},{"title":"Emma"}]}
 * // -> 201 {"shelf":{"id":"...","name":"Reference"},"books":[{"id":"...","title":"Dune"},{"id":"...","title":"Emma"}]}
 * }
 *
 * @param  id    The unique identifier.
 * @param  name  The shelf name.
 * @param  books The books on the shelf, read through the book's own key.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto
@GenerateStack(path = "/shelves")
@ExposeRest
@GenerateTests
public record Shelf(
    @Nullable UUID id, @NotBlank String name,

    @Relationship(type = RelationshipType.ONE_TO_MANY, mappedBy = "shelf", generate = {
        RelationshipFeature.FIND, RelationshipFeature.COUNT, RelationshipFeature.CREATE_WITH_CHILDREN
    }) @Nullable Set<Book> books){
}
