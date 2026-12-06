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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Dedupe;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;

/**
 * A tenant's scanned receipt, with its files attached under {@code /api/receipts/{id}/files}.
 *
 * <p>
 * The files of a receipt are exactly as visible as the receipt: every file route reads the receipt through the
 * generated service first, whose by-id read Hibernate confines to the request's tenant, so another tenant naming
 * the receipt's id is answered {@code 404}, as for a receipt that does not exist, on the listing, a download, an
 * upload and a removal alike.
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
 * Receipt receipt = new Receipt(null, "Taxi to the airport");
 * }
 *
 * @param  id    the identifier, allocated on create.
 * @param  title what the receipt is for.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped
@StoreFile(dedupe = Dedupe.CHECKSUM)
public record Receipt(@Nullable UUID id, String title) {}
