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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschemajpa;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * A folder in a tenant's archive, persisted through JPA in the tenant's own schema.
 *
 * <p>
 * Each tenant's folders live in a table of the tenant's own schema, so the {@code code} is unique within a tenant
 * only: the generated migration makes the constraint a plain {@code UNIQUE (code)}, and two tenants may both keep a
 * folder {@code TAX}. Hibernate and the framework borrow every connection from the one routing data source, which
 * selects the schema of the tenant the request names; a request naming none is refused.
 * </p>
 *
 * @param  id    the identifier, allocated on create.
 * @param  code  the folder's code, unique within its tenant's schema.
 * @param  pages how many pages it holds.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@TenantScoped(strategy = "SCHEMA")
@Queryable(filterable = true, count = true)
@GenerateMigration
@ExposeRest
public record Folder(@Nullable UUID id, @Unique String code, int pages) {}
