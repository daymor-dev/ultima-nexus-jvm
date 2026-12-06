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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;

/**
 * A parcel reachable over gRPC through one unified DTO.
 *
 * <p>
 * The {@code SINGLE} topology binds one record both ways. The gRPC service
 * builds that record from each request and maps it onto the domain model
 * through the generated DTO mapper, the same path the REST surface takes.
 * </p>
 *
 * {@snippet :
 *
 * Parcel parcel = new Parcel(null, "PKG-1", 1200);
 * }
 *
 * @param  id     the identifier, assigned on save.
 * @param  label  the label printed on the parcel.
 * @param  weight the parcel's weight in grams.
 * @author        Malcolm Rozé
 * @see           Ticket
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@PersistJpa
@ExposeGrpc
@GenerateTests
public record Parcel(@Nullable UUID id, String label, @Nullable Integer weight) {}
