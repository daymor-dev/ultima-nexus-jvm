/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.jobs;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;

/**
 * A label that belongs to one subject, or to nobody.
 *
 * <p>
 * An owned row has no HTTP surface here: labels are written by the
 * {@link LabelWriter} background job, which has no signed-in caller and so acts as
 * the declared system actor {@code labeler}. The generated service applies its
 * validation, events and ownership rules to that actor, so the label is stored
 * owned by {@code system:labeler}. A call made with nobody acting would store it
 * with no owner instead; an actor holding {@code ADMIN}, the role
 * {@code sharedRoles} admits, would store it shared on purpose.
 * </p>
 *
 * {@snippet :
 *
 * Label shared = new Label(null, "rock", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  text  The label text (non-blank).
 * @param  owner The subject the label belongs to; {@code null} means shared.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistR2dbc
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
public record Label(@Nullable UUID id, @NotBlank String text, @Nullable String owner) {}
