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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschema;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * A tenant's ledger, persisted through jOOQ and soft-deleted.
 *
 * <p>
 * The tables render without their schema, so the connection the framework routes to the tenant's schema decides which
 * tenant's ledgers every statement reaches: lookups, pages, counts, aggregates, updates and the soft delete alike.
 * </p>
 *
 * <p>
 * Its htmx screens list, create and edit a tenant's ledgers; the generated full-stack frontend test drives them
 * as a tenant and empties the table through the jOOQ {@code DSLContext} between tests.
 * </p>
 *
 * @param  id      the identifier, allocated on create.
 * @param  code    the ledger's code, unique within its tenant's schema.
 * @param  balance the ledger's balance, totalled by the aggregate route.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(softDelete = true))
@GenerateFrontend(backends = "htmx")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@TenantScoped(strategy = "SCHEMA")
@PersistJooq
@Queryable(filterable = true, count = true, aggregate = true)
@GenerateMigration
@ExposeRest
public record Ledger(@Nullable UUID id, @Unique String code, @Aggregatable long balance) {}
