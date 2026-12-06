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

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * A pallet stored in a depot, with a delivery note attached.
 *
 * <p>
 * The pallet references its depot by identifier: a write naming another tenant's depot is refused as a missing one,
 * and the reference of a pallet read as another tenant's depot's reads as none. Its delivery note is a file kept
 * under the tenant's own prefix of the object store, served only after the pallet itself was read as the caller's
 * tenant.
 * </p>
 *
 * @param  id      the identifier, allocated on create.
 * @param  barcode the pallet's barcode, unique within its tenant.
 * @param  depot   the depot the pallet is stored in.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped
@PersistR2dbc
@Queryable(filterable = true, count = true)
@StoreFile(name = "note", contentTypes = "text/plain", maxSize = "16KB")
@GenerateMigration
@ExposeReactiveRest
public record Pallet(
    @Nullable UUID id, @Unique String barcode,
    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND) @Nullable Depot depot) {}
