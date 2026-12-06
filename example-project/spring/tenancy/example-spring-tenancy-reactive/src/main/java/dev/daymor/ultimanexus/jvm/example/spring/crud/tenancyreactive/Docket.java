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
 * A tenant's dispatch docket, with its scanned pages stored by content under {@code /api/dockets/{id}/files}.
 *
 * <p>
 * The pages declare {@code dedupe = Dedupe.CHECKSUM}: identical bytes are stored once, within a tenant. The ledger of
 * shared objects is the tenant's own (a row per tenant and checksum) and every object sits under the tenant's key
 * prefix, so two tenants uploading the same page each get an object of their own, and neither learns that the other
 * holds it.
 * </p>
 *
 * {@snippet :
 *
 * Docket docket = new Docket(null, "D-2026-0042");
 * }
 *
 * @param  id        the identifier, allocated on create.
 * @param  reference the docket's reference.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped
@PersistR2dbc
@GenerateMigration
@ExposeReactiveRest
@StoreFile(dedupe = Dedupe.CHECKSUM)
public record Docket(@Nullable UUID id, String reference) {}
