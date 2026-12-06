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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;

/**
 * Domain record showcasing database-free messaging output under a
 * {@code SPLIT} DTO topology on a <em>plain</em> record.
 *
 * <p>
 * {@code Geofence} is a plain spec record — it does not implement
 * {@code Identifiable} and writes no builder. {@link GenerateDto} with
 * {@code mode = SPLIT} therefore makes the framework generate a
 * standalone {@code GeofenceModel implements Identifiable<UUID>} as the
 * domain type (exactly as {@code SINGLE} mode does), alongside the
 * distinct {@code GeofenceRequest} / {@code GeofenceResponse} wire records.
 * {@link ExposeMessaging} with {@code direction = "OUTBOUND"} replaces
 * the JPA persistence with a publish-only output adapter while keeping
 * the REST input that drives the writes. The output adapter and the
 * published {@code Geofence*Event} records are typed on the generated
 * {@code GeofenceModel} domain type, the same type the JPA-backed event
 * path publishes, so a domain event never carries a transport DTO. A
 * {@code POST /geofences} therefore assigns a fresh {@code UUID} and
 * publishes a {@code GeofenceCreatedEvent} carrying the {@code GeofenceModel},
 * with no database.
 * </p>
 *
 * {@snippet :
 *
 * Geofence geofence = new Geofence(null, "north-tower");
 * }
 *
 * @param  id    The unique identifier, assigned by the output adapter.
 * @param  label The geofence label (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SPLIT)
@GenerateStack
@ExposeMessaging(destination = "geofence", direction = "OUTBOUND")
public record Geofence(@Nullable UUID id, @NotBlank String label) {}
