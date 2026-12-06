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

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * One item of a {@link Checklist}.
 *
 * <p>
 * The item has no screens of its own: the checklist's form edits it. Its {@code position} is the framework's - the
 * editor stores each item with its index in the list saved, from {@code 0}, and the checklist's items are read in that
 * order - so it is {@code @Nullable} and never typed into the form. Every other scalar property, here the text and
 * the quantity, is an input of a row.
 * </p>
 *
 * {@snippet :
 *
 * ChecklistItem socks = new ChecklistItem(null, "Socks", 3, null, null);
 * }
 *
 * @param  id        The unique identifier.
 * @param  text      What to do or bring.
 * @param  quantity  How many, when it is a thing to bring.
 * @param  position  The place of the item in its checklist, from {@code 0}, set by the editor.
 * @param  checklist The checklist the item belongs to.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack
@GenerateDto
@Queryable(filterable = true)
public record ChecklistItem(
    @Nullable UUID id, @NotBlank String text, @Nullable Integer quantity, @Nullable Integer position,

    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND)
    @Nullable Checklist checklist) {}
