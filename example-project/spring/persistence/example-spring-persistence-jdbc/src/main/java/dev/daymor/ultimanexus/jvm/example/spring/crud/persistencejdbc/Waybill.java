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
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * Waybill entity showcasing the audit columns on the Spring Data JDBC backend, with a generated split DTO.
 *
 * <p>
 * {@code auditable = true} maps {@code created_at}, {@code created_by}, {@code last_modified_at} and
 * {@code last_modified_by}, stamped by Spring Data's auditing on every insert and update, and the last-modified
 * instant is the {@code Last-Modified} validator of every read. Together with {@code versioned = true} the
 * waybill is guarded by an {@code ETag} as well.
 * </p>
 *
 * {@snippet :
 *
 * Waybill waybill = new Waybill(null, "WB-2026-001");
 * }
 *
 * @param  id     The unique identifier.
 * @param  number The waybill number.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateStack(entity = @EntityConfig(versioned = true, auditable = true))
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Waybill(@Nullable UUID id, String number) {

}
