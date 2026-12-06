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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * Diary entity showcasing the audit trail of an owned entity on the reactive stack.
 *
 * <p>
 * {@code @History(readRoles = "COURIER")} puts the trail under a role of its own, so a {@code VIEWER} reads
 * the diary entries the role matrix admits but not how they were edited. {@link OwnedBy} narrows the rows, and
 * the trail follows it: a courier reads the history of their own entries and of none another courier owns.
 * </p>
 *
 * <p>
 * {@code @GenerateFrontend(backends = "compose")} renders on the multiplatform client, which reads the trail over
 * the REST endpoint below; no server-side timeline is generated, so the application needs no blocking history
 * port and the context starts on the reactive stack.
 * </p>
 *
 * <p>
 * The entries are also written from broker messages, which carry no signed-in user: the consumers act as the
 * configured messaging principal, so a message files and changes only that principal's entries and the trail records
 * that principal as the author of each revision.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/diaries/{id}/history answers 200 for the owner, 404 for another courier, 403 for a VIEWER
 * }
 *
 * @param  id    The unique identifier.
 * @param  entry The diary entry (non-nullable).
 * @param  owner The subject the entry belongs to.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@ExposeReactiveMessaging
@PersistR2dbc
@Secured(readRoles = {
    "COURIER", "VIEWER"
}, writeRoles = "COURIER")
@OwnedBy("owner")
@Events
@GenerateFrontend(backends = "compose")
@History(readRoles = "COURIER")
public record Diary(@Nullable UUID id, String entry, @Nullable String owner) {}
