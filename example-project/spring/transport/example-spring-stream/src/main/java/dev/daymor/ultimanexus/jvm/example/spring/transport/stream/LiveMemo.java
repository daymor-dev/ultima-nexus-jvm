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
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A memo whose live change feed is guarded by role.
 *
 * <p>
 * {@code @Secured} holds over the Server-Sent Events feed as over REST: a request without a token is refused by the
 * security chain, a caller holding none of the memo's roles is refused with {@code 403}, and a caller holding the
 * {@code USER} role receives a change event for every memo that commits.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/live-memos/stream with a bearer token receives one event per change of the caller's own memos
 * }
 *
 * @param  id   the identifier, assigned on save.
 * @param  text the memo's text.
 * @author      Malcolm Rozé
 * @see         LiveOrder
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@Events
@ExposeStream
@Secured(readRoles = "USER", writeRoles = "USER")
@GenerateTests
public record LiveMemo(@Nullable UUID id, String text) {}
