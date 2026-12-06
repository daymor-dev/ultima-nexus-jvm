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
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * A channel buoy showcasing a soft delete on the jOOQ backend, with a generated split DTO.
 *
 * <p>
 * jOOQ has no soft delete of its own, so {@code softDelete = true} makes the framework create a {@code deleted} flag
 * column in the migration, and have the generated adapter flag the row in one statement on {@code DELETE}. Every
 * read -- by id, the page, the count -- sees the visible rows alone, a write to a hidden buoy answers {@code 404} and
 * cannot bring it back, and a second delete of a hidden buoy answers {@code 404} like an unknown id.
 * {@code restorable = true} adds {@code POST /api/buoys/{id}/restore}, which answers {@code 204} and shows the row
 * again (and {@code 404} for a buoy that is not deleted), and {@code GET /api/buoys/deleted}, which lists the trash.
 * </p>
 *
 * {@snippet :
 *
 * Buoy buoy = new Buoy(null, "channel-12");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The buoy name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@PersistJooq
@Queryable(filterable = true)
@GenerateMigration
@GenerateTests
public record Buoy(@Nullable UUID id, String name) {

}
