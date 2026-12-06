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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschemareactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * A parcel in a tenant's depot, persisted through R2DBC on the reactive stack.
 *
 * <p>
 * Each tenant's parcels live in a table of the tenant's own schema, so its {@code code} is unique within a tenant
 * only: two tenants may both hold a parcel {@code P-1}. The framework routes every R2DBC connection to the schema of
 * the tenant the request's Reactor context carries, and refuses a request naming no tenant.
 * </p>
 *
 * @param  id     the identifier, allocated on create.
 * @param  code   the parcel's code, unique within its tenant's schema.
 * @param  weight the parcel's weight in grams, totalled by the aggregate route.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@TenantScoped(strategy = "SCHEMA")
@PersistR2dbc
@Queryable(filterable = true, count = true, aggregate = true)
@GenerateMigration
@ExposeReactiveRest
public record Parcel(@Nullable UUID id, @Unique String code, @Aggregatable int weight) {}
