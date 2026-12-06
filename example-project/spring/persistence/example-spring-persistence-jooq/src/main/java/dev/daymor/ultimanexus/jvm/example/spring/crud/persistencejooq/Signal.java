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
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;

/**
 * A signal flag, persisted through jOOQ with the audit columns, and a generated split DTO.
 *
 * <p>
 * {@code auditable = true} maps {@code created_at}, {@code created_by}, {@code last_modified_at} and
 * {@code last_modified_by}. jOOQ has no auditing of its own, so the generated adapter writes them in the same
 * statement as the row: a new row records one instant and author as both created and last modified, and a rewrite
 * moves only the last-modified pair. The author comes from the application's {@code AuditorAware} bean, the instant
 * from the server clock, and the last-modification instant is the {@code Last-Modified} validator of every read.
 * </p>
 *
 * {@snippet :
 *
 * Signal signal = new Signal(null, "all-clear");
 * }
 *
 * @param  id   The unique identifier.
 * @param  code The signal code.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack(entity = @EntityConfig(auditable = true))
@PersistJooq
@GenerateMigration
@ExposeRest
@GenerateTests
public record Signal(@Nullable UUID id, String code) {

}
