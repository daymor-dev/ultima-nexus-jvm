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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyreactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;
import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * A depot of a tenant's business, persisted through R2DBC on the reactive stack.
 *
 * <p>
 * Its {@code code} is unique within a tenant only: the generated migration makes the constraint
 * {@code UNIQUE (tenant_id, code)}, so two tenants may both open a depot {@code HQ}. Deleting a depot hides it, and the
 * trash and the restore are confined to the tenant like every other route, as is its audit trail and the messages of
 * its broker consumers; the bulk delete hides only the rows of the caller's tenant.
 * </p>
 *
 * @param  id       the identifier, allocated on create.
 * @param  code     the depot's code, unique within its tenant.
 * @param  capacity how many pallets fit in, totalled by the aggregate route.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@TenantScoped
@PersistR2dbc
@Queryable(filterable = true, count = true, aggregate = true)
@Bulk(operations = BulkOperation.DELETE_ALL_BY_ID)
@History
@GenerateMigration
@ExposeReactiveRest
@ExposeReactiveMessaging
public record Depot(@Nullable UUID id, @Unique String code, @Aggregatable int capacity) {}
