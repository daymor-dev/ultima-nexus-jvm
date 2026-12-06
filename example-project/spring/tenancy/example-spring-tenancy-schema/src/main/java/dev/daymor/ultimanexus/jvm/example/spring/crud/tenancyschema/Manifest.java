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

import dev.daymor.ultimanexus.jvm.annotation.Dedupe;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;

/**
 * A tenant's shipping manifest, persisted through Spring Data JDBC, with its scanned pages attached under
 * {@code /api/manifests/{id}/files}.
 *
 * <p>
 * The file rows and the ledger of the deduplicated pages live in the tenant's own schema, and every object is stored
 * under the tenant's key prefix: two tenants uploading the same bytes each get an object, a file row and a ledger row
 * of their own, and neither learns that the other holds them. {@code files reconcile} reads each tenant's schema with
 * that tenant bound, within its prefix.
 * </p>
 *
 * {@snippet :
 *
 * Manifest manifest = new Manifest(null, "MF-0042");
 * }
 *
 * @param  id        the identifier, allocated on create.
 * @param  reference the manifest's reference.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped(strategy = "SCHEMA")
@PersistJdbc
@GenerateMigration
@ExposeRest
@StoreFile(dedupe = Dedupe.CHECKSUM)
public record Manifest(@Nullable UUID id, String reference) {}
