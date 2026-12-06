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

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * An unconditional grant: the invitee reads the note, and receives its change events, for as long as the share
 * exists. Deleting the share revokes both.
 *
 * @param  id      The unique identifier.
 * @param  note    The note the share opens.
 * @param  inviter The subject who owns the note and issued the share.
 * @param  invitee The subject the note is opened to.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@PersistJpa
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "inviter", sharedReadable = false)
public record LiveNoteShare(
    @Nullable UUID id, @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable LiveNote note,
    @Nullable String inviter, String invitee) {}
