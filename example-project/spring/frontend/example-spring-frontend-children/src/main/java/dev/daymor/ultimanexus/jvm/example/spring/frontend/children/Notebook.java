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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.children;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.ListView;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A notebook whose pages are an ordered list, edited in place, and whose pages have rules of their own.
 *
 * <p>
 * Anyone with the {@code USER} role may read and change a notebook, but its {@link NotebookPage pages} are written by
 * {@code EDITOR}s only, and a page whose text starts with {@code Sealed} is refused to everyone. The editor stores the
 * pages through the notebook's form, which the notebook's roles alone admit, so it asks the pages' own rules as well:
 * the same answer on every screen and endpoint that edits them.
 * </p>
 *
 * {@snippet :
 *
 * Notebook field = new Notebook(null, "Field notes", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The notebook's name.
 * @param  pages The pages, in the order the notebook lists them, edited in place on the notebook's form.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto
@GenerateFrontend
@ListView(columns = "title")
@Secured(readRoles = "USER", writeRoles = "USER")
public record Notebook(
    @Nullable UUID id, @NotBlank String title,

    @Relationship(type = RelationshipType.ONE_TO_MANY, mappedBy = "notebook", orderBy = "position", generate = {
        RelationshipFeature.FIND, RelationshipFeature.CHILDREN_EDITOR
    }) @Nullable Set<NotebookPage> pages){
}
