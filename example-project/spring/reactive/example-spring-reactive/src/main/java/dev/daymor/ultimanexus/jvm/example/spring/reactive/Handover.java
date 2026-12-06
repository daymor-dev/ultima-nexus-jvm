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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.Transition;

/**
 * A parcel a courier handed over, created only by {@link HandoverDesk} and then moved through its lifecycle.
 *
 * <p>
 * The stack keeps the generated save through {@link CrudOperation#SAVE_INTERNAL} and exposes no create route. The
 * entity is owned and has a state machine, and lists neither an update nor a delete: the generated store still
 * fulfils the whole owned write port the transitions write through.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/handover-desk {"label":"crate"} as alice -> 201, a row owned by alice
 * // POST /api/handovers/{id}/confirm as alice -> 200, status CONFIRMED
 * }
 *
 * @param  id      The unique identifier.
 * @param  label   What was handed over.
 * @param  courier The courier who owns the handover, decided by the desk.
 * @param  status  The lifecycle state, server-owned.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.SAVE_INTERNAL, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL
})
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy(value = "courier", sharedReadable = false)
@StateMachine(field = "status")
// No party on the transitions: by = OWNER needs a second subject (@OwnedBy(alsoReadableBy)), and @OwnedBy(courier)
// already narrows every read and write to the owner, so another courier gets 404 (HandoverInternalSaveFT).
@Transition(from = "PENDING", on = "confirm", to = "CONFIRMED")
@Transition(from = "PENDING", on = "cancel", to = "CANCELLED")
public record Handover(
    @Nullable UUID id,

    String label,

    @Nullable String courier,

    HandoverStatus status) {

}
