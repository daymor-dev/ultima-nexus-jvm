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

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;

/**
 * Lantern entity showcasing the lookup by business key on the jOOQ backend.
 *
 * <p>
 * {@link BusinessKey} adds a second way of naming one lantern, {@code GET /api/lanterns/by-business-key/{code}}, and
 * the
 * unique constraint that makes the code name a single row. The lookup is read through the same template as every other
 * read, joined to the visibility of the soft delete: a deleted lantern answers {@code 404} to its code exactly as it
 * does to its id, and answers {@code 200} again once it is restored.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/lanterns/by-business-key/LAN-2026-001 -> 200 with the lantern, 404 when none (or only a deleted one)
 * }
 *
 * @param  id   The unique identifier.
 * @param  code The lantern code, unique across every lantern.
 * @param  note A free-text note.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@PersistJooq
@GenerateMigration
@GenerateTests
public record Lantern(@Nullable UUID id, @BusinessKey String code, String note) {

}
