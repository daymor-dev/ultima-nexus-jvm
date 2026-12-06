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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;

/**
 * Reactively persisted, owned record carrying files: the reactive proof that a row's files are exactly as visible
 * as the row.
 *
 * <p>
 * Every courier holds the role the routes require, so only {@link OwnedBy} separates them: another courier's pouch,
 * its files, its seal and the previews derived from the seal answer {@code 404} on every file route, exactly like a
 * pouch that does not exist, and a refused upload or removal stores, derives and announces nothing. A pouch nobody
 * owns is shared: every courier reads its files, and only a {@code DISPATCHER} may add or remove one
 * ({@code PouchFileOwnershipFT}).
 * </p>
 *
 * {@snippet :
 *
 * Pouch pouch = new Pouch(null, "P-1", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The pouch label (non-nullable).
 * @param  owner The courier owning the pouch; decided by the framework, {@code null} for a shared pouch.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@StoreFile(contentTypes = "text/plain", maxSize = "1KB")
@StoreFile(name = "seal", contentTypes = "image/png", maxSize = "64KB", single = true, inspectors = PngSignature.class)
@StoreFile(name = "sealPreview", derivedFrom = "seal", derivation = SealPreviews.class)
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy(value = "owner", sharedRoles = "DISPATCHER")
public record Pouch(@Nullable UUID id, @NotBlank String label, @Nullable String owner) {}
