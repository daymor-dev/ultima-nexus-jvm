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

/**
 * A checklist whose items are an ordered list, edited in place on its generated form.
 *
 * <p>
 * {@link RelationshipFeature#CHILDREN_EDITOR} on {@code items}, with {@code orderBy} naming the item's
 * {@code position}, shows the items below the checklist when it is edited: the Vaadin form and the htmx edit page list
 * them as rows with an input for each of the item's properties, and let a person add a row, edit it, move it up or
 * down and remove it. One save stores the whole list in one transaction through the item's own service, each item
 * with its place in the list as its position, and the page shows what is stored.
 * </p>
 *
 * {@snippet :
 *
 * Checklist packing = new Checklist(null, "Packing", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The checklist's name.
 * @param  items The items, in the order the checklist lists them, edited in place on the checklist's form.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto
@GenerateFrontend
@ListView(columns = "title")
public record Checklist(
    @Nullable UUID id, @NotBlank String title,

    @Relationship(type = RelationshipType.ONE_TO_MANY, mappedBy = "checklist", orderBy = "position", generate = {
        RelationshipFeature.FIND, RelationshipFeature.CHILDREN_EDITOR
    }) @Nullable Set<ChecklistItem> items){
}
