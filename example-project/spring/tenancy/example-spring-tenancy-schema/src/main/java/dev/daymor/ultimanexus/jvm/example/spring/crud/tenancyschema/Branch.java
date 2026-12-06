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
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * A branch of a tenant's business, persisted through Spring Data JDBC.
 *
 * <p>
 * Its {@code code} is unique within a tenant only, because each tenant's branches live in a table of the tenant's own
 * schema: the generated migration makes the constraint a plain {@code UNIQUE (code)}, and two tenants may both open a
 * branch {@code HQ}.
 * </p>
 *
 * <p>
 * Its htmx screens list, create and edit a tenant's branches; the generated full-stack frontend test drives them
 * as a tenant and empties the table through the JDBC aggregate template between tests.
 * </p>
 *
 * @param  id        the identifier, allocated on create.
 * @param  code      the branch's code, unique within its tenant.
 * @param  headcount how many people work there, totalled by the aggregate route.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateFrontend(backends = "htmx")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@TenantScoped(strategy = "SCHEMA")
@PersistJdbc
@Queryable(filterable = true, count = true, aggregate = true)
@GenerateMigration
@ExposeRest
public record Branch(@Nullable UUID id, @Unique String code, @Aggregatable int headcount) {}
