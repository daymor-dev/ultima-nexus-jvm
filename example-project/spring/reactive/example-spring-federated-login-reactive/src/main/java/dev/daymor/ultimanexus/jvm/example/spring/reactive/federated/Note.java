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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.federated;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Note entity showing that a federated sign-in is indistinguishable downstream
 * on the reactive stack too.
 *
 * <p>
 * The roles named here are the ones the application's own account carries, and
 * they are matched the same way whether the caller arrived with a bearer token
 * or through a provider — which is the whole point of resolving an outside
 * identity to a local account before any authorisation runs.
 * </p>
 *
 * {@snippet :
 *
 * Note note = new Note(null, "Read after the commute");
 * }
 *
 * @param  id   The unique identifier.
 * @param  text The note body (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Secured(readRoles = "USER", writeRoles = "ADMIN")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Note(@Nullable UUID id, String text) {}
