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

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A courier's own jotting, whose deletion can be undone, on the reactive stack.
 *
 * <p>
 * {@code softDelete = true} with {@code restorable = true} on an {@link OwnedBy} entity: a delete hides the row, and
 * the restore and the trash listing take the caller's scope like every other owned operation, so a courier restores
 * and lists their own deleted jottings and no other courier's. The scope sits in the one statement that shows the
 * row again, so a jotting that belongs to somebody else answers {@code 404} exactly like an id that does not exist,
 * over {@code POST /api/jottings/{id}/restore}, {@code GET /api/jottings/deleted} and the {@code jottingRestore}
 * broker function, which acts as the configured messaging principal.
 * </p>
 *
 * <p>
 * The bulk delete ({@code DELETE /bulk}) goes through the same single-row delete, so it soft-deletes too: the rows
 * stay, hidden and restorable and only the caller's own.
 * </p>
 *
 * {@snippet :
 *
 * Jotting jotting = new Jotting(null, "Gate code changed", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  body  The jotting text (non-blank).
 * @param  owner The courier owning the jotting; decided by the framework.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@ExposeReactiveRest
@ExposeReactiveMessaging
@PersistR2dbc
@Bulk(operations = BulkOperation.DELETE_ALL_BY_ID)
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy("owner")
public record Jotting(@Nullable UUID id, @NotBlank String body, @Nullable String owner) {}
