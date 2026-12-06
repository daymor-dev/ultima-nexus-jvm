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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.account;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A note that belongs to the account that wrote it.
 *
 * <p>
 * The owner is the account identifier the access token names ({@code sub}), never the username, so a note stays with
 * its account when the username changes. Deleting the account deletes its notes: the account module runs the
 * framework's owner erasure before it removes the account itself.
 * </p>
 *
 * {@snippet :
 *
 * Note note = new Note(null, "Buy milk", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  text  The note body (non-nullable).
 * @param  owner The account the note belongs to.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy("owner")
public record Note(@Nullable UUID id, String text, @Nullable String owner) {}
