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

package dev.daymor.ultimanexus.jvm.example.spring.transport.grpc;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.DtoField;
import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;

/**
 * A support ticket reachable over gRPC through separate request and
 * response records.
 *
 * <p>
 * The {@code SPLIT} topology decides what a caller may write: the
 * identifier is server-allocated and the resolution is read-only, so
 * neither is on the request record. The gRPC service converts its messages
 * through the same records the REST surface binds, so a resolution a
 * caller sends is ignored over gRPC exactly as it is over HTTP, and the
 * request record's constraints — a subject, a priority that is not
 * negative — refuse an invalid body over both.
 * </p>
 *
 * {@snippet :
 *
 * Ticket ticket = new Ticket(null, "Printer jammed", 2, null);
 * }
 *
 * @param  id         the identifier, assigned on save.
 * @param  subject    what the ticket is about.
 * @param  priority   how urgent the ticket is.
 * @param  resolution how the ticket was resolved, set by the service and
 *                    never by a caller.
 * @author            Malcolm Rozé
 * @see               Parcel
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SPLIT)
@GenerateStack
@PersistJpa
@ExposeGrpc
@GenerateTests
public record Ticket(
    @Nullable UUID id, @NotBlank String subject, @PositiveOrZero @Nullable Integer priority,
    @DtoField(readOnly = true) @Nullable String resolution) {}
