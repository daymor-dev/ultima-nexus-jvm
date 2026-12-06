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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyrelational;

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
 * Every file route reads the manifest through the generated service first, whose by-id read the JDBC adapter
 * confines to the request's tenant, so another tenant naming the manifest's id is answered {@code 404}, as for a
 * manifest that does not exist, before a byte is read, stored or removed.
 * </p>
 *
 * <p>
 * Its files are stored by content ({@code dedupe = Dedupe.CHECKSUM}), once per tenant: the ledger of shared objects
 * is the tenant's own and every object is kept under its tenant's key prefix, so two tenants uploading the same
 * bytes each get an object of their own and neither learns that the other holds them.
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
@TenantScoped
@PersistJdbc
@GenerateMigration
@ExposeRest
@StoreFile(dedupe = Dedupe.CHECKSUM)
public record Manifest(@Nullable UUID id, String reference) {}
