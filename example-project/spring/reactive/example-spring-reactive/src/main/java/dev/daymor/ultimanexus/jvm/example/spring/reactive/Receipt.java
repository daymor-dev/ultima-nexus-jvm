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

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * Receipt entity showcasing the lookup by business key on the reactive R2DBC stack, narrowed to its owner.
 *
 * <p>
 * {@link BusinessKey} adds a second way of naming one receipt, {@code GET /api/receipts/by-business-key/{reference}},
 * and the unique constraint that makes the reference name a single row. {@link OwnedBy} narrows it exactly as the
 * lookup
 * by id: the reference is matched among the rows the caller may read, so another courier's receipt answers {@code 404}
 * to a caller who knows or guesses its reference, as a reference no receipt carries does.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/receipts/by-business-key/RCP-2026-001 as the receipt's courier -> 200
 * // GET /api/receipts/by-business-key/RCP-2026-001 as any other courier -> 404
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The receipt reference, unique across every receipt.
 * @param  body      The receipt text.
 * @param  owner     The courier the receipt belongs to.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy("owner")
public record Receipt(
    @Nullable UUID id, @BusinessKey @NotBlank String reference, @NotBlank String body, @Nullable String owner) {}
