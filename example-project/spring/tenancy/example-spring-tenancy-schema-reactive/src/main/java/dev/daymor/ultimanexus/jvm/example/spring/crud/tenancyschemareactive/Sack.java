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

import dev.daymor.ultimanexus.jvm.annotation.Dedupe;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;

/**
 * A sack of post in a tenant's depot, with its delivery notes attached under {@code /api/sacks/{id}/files}.
 *
 * <p>
 * The file rows and the ledger of the deduplicated notes live in the tenant's own schema, and every object is stored
 * under the tenant's key prefix: two tenants uploading the same bytes each get a file row, a ledger row and an object
 * of their own. The file routes read the sack through the
 * generated service first, which runs in the tenant's schema, so another tenant naming the sack's id is answered
 * {@code 404}. {@code files reconcile} reads each tenant's schema with that tenant in the context of its queries.
 * </p>
 *
 * {@snippet :
 *
 * Sack sack = new Sack(null, "S-17");
 * }
 *
 * @param  id    the identifier, allocated on create.
 * @param  label the sack's label.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped(strategy = "SCHEMA")
@PersistR2dbc
@GenerateMigration
@ExposeReactiveRest
@StoreFile(dedupe = Dedupe.CHECKSUM)
public record Sack(@Nullable UUID id, String label) {}
