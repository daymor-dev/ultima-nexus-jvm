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
 * A genre books are filed under.
 *
 * <p>
 * The inverse side of {@link Book#genres()}: it holds no join table, yet reads
 * its books from here — {@code GET /genres/{id}/books} and its {@code /count}.
 * The book's stack serves both, because the join table is the book's.
 * </p>
 *
 * {@snippet :
 *
 * Genre genre = new Genre(null, "Science fiction", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  name  The genre name.
 * @param  books The books filed under the genre.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto
@GenerateStack
@ExposeRest
@GenerateTests
public record Genre(
    @Nullable UUID id, @NotBlank String name,

    @Relationship(type = RelationshipType.MANY_TO_MANY, mappedBy = "genres", generate = {
        RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Book> books){
}
