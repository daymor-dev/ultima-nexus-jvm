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

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * A signal mast showcasing a soft delete on the jOOQ backend for an entity that is its own domain type.
 *
 * <p>
 * Like {@link Buoy} it hides a deleted row instead of removing it and can be restored, but it has no generated model
 * beside the entity, so the adapter returns the stored entity without crossing a mapper.
 * </p>
 *
 * {@snippet :
 *
 * Mast mast = new Mast(null, "north-pier");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The mast name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@PersistJooq
@Queryable(filterable = true)
@GenerateMigration
@GenerateTests
public record Mast(@Nullable UUID id, String name) {

}
