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

package dev.daymor.ultimanexus.jvm.example.spring.transport.stream;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeStream;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.ReadGrant;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A note whose live change feed shows each caller only their own notes.
 *
 * <p>
 * {@code @OwnedBy} narrows the Server-Sent Events feed exactly as it narrows the REST list: two callers holding the
 * {@code USER} role both reach the feed, and each receives a change event only for a note they own. A note another
 * caller creates, changes or deletes never reaches them.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/live-notes/stream as alice receives alice's notes only; bob's never arrive
 * }
 *
 * @param  id    the identifier, assigned on save.
 * @param  text  the note's text.
 * @param  owner the subject the note belongs to, set to the caller on save.
 * @author       Malcolm Rozé
 * @see          LiveMemo
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@PersistJpa
@Events
@ExposeStream
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(
    value = "owner",
    readableVia = @ReadGrant(entity = LiveNoteShare.class, targetProperty = "note", subjectProperty = "invitee"))
public record LiveNote(@Nullable UUID id, String text, @Nullable String owner) {}
