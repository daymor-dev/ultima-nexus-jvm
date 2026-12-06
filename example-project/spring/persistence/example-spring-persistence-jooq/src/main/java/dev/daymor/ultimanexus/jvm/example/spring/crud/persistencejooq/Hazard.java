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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejooq;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;

/**
 * Hazard entity a {@link Waypoint} can be tagged with, showing a
 * many-to-many relationship persisted by the jOOQ backend.
 *
 * <p>
 * The association lives in the {@code waypoint_hazard} join table the
 * migration generator emits. Because jOOQ tracks no changes, the adapter
 * rewrites a waypoint's whole hazard membership on every save: the
 * collection the caller supplies is the desired set, not a delta.
 * </p>
 *
 * {@snippet :
 *
 * Hazard hazard = new Hazard(null, "shallow-water");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The hazard name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJooq
@GenerateMigration
@GenerateTests
public record Hazard(@Nullable UUID id, String name) {

}
