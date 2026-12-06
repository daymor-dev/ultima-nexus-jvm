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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * Parcel entity showcasing a soft delete on the Spring Data JDBC backend, with a generated split DTO.
 *
 * <p>
 * Spring Data JDBC has no soft delete of its own, so {@code softDelete = true} makes the framework map an insert-only
 * {@code deleted} flag column, create it in the migration, and have the generated adapter flag the row in one
 * statement on {@code DELETE}. Every read -- by id, the page, the count -- sees the visible rows alone, a write to a
 * hidden parcel answers {@code 404} and cannot bring it back, and a second delete of a hidden parcel answers
 * {@code 404} like an unknown id. {@code restorable = true} adds {@code POST /api/parcels/{id}/restore}, which answers
 * {@code 204} and shows the row again (and {@code 404} for a parcel that is not deleted), and
 * {@code GET /api/parcels/deleted}, which lists the trash.
 * </p>
 *
 * {@snippet :
 *
 * Parcel parcel = new Parcel(null, "PKG-2026-001");
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The parcel label.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Parcel(@Nullable UUID id, String label) {

}
