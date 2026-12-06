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
import dev.daymor.ultimanexus.jvm.annotation.PreAuth;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * One page of a {@link Notebook}, with rules of its own.
 *
 * <p>
 * Pages are read by {@code USER}s and written by {@code EDITOR}s. The save expression has a part that reads the caller
 * alone ({@code !hasRole('SUSPENDED')}, decided once for a whole list) and a part that reads the page
 * ({@code !#body.text.startsWith('Sealed')}, decided for each page the editor creates, changes or removes).
 * </p>
 *
 * {@snippet :
 *
 * NotebookPage first = new NotebookPage(null, "Arrived", null, null);
 * }
 *
 * @param  id       The unique identifier.
 * @param  text     What the page says.
 * @param  position The place of the page in its notebook, from {@code 0}, set by the editor.
 * @param  notebook The notebook the page belongs to.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateStack
@GenerateDto
@Queryable(filterable = true)
@Secured(
    readRoles = "USER",
    writeRoles = "EDITOR",
    preAuthorize = @PreAuth(save = "!hasRole('SUSPENDED') and !#body.text.startsWith('Sealed')"))
public record NotebookPage(
    @Nullable UUID id, @NotBlank String text, @Nullable Integer position,

    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND)
    @Nullable Notebook notebook) {}
