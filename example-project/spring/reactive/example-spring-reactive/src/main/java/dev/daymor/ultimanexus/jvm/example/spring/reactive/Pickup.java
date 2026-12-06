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

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.Transition;
import dev.daymor.ultimanexus.jvm.annotation.TransitionBy;

/**
 * A pickup a sender asks a carrier for, moved through its lifecycle by transitions that are methods of the record.
 *
 * <p>
 * The pickup is owned by its sender and names a carrier as the second subject, so each transition is reserved to one
 * of the two: only the sender schedules a window ({@code by = OWNER}) and only the carrier collects the parcel
 * ({@code by = PARTY}). Both transitions carry their effect in a method, which is the case the generated unit and
 * controller-slice tests of an owned entity cover: the use case loads and writes the row inside the scope the
 * transition narrows the caller's to, and a courier who is neither party gets {@code 404} and leaves the row unchanged
 * ({@code PickupTransitionFT}).
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/pickups/{id}/schedule {"window":"morning"} as the sender -> 200, status SCHEDULED
 * // POST /api/pickups/{id}/collect as the carrier -> 200, status COLLECTED
 * }
 *
 * @param  id      The unique identifier.
 * @param  address Where the parcel is picked up.
 * @param  sender  The courier who owns the pickup, stamped from the caller when the request names none.
 * @param  carrier The second subject, who collects the parcel.
 * @param  window  The window the sender scheduled, absent until then.
 * @param  status  The lifecycle state, server-owned.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(functional = false, frontendLogic = false, frontendRender = false, frontendFullstack = false)
@ExposeReactiveRest
@PersistR2dbc
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy(value = "sender", sharedReadable = false, alsoReadableBy = "carrier")
@StateMachine(field = "status")
public record Pickup(
    @Nullable UUID id,

    String address,

    @Nullable String sender,

    String carrier,

    @Nullable String window,

    PickupStatus status) {

    /**
     * Schedules a requested pickup for a window; only the sender may.
     *
     * @param  slot The window the carrier is expected in.
     * @return      The scheduled pickup.
     */
    @Transition(from = "REQUESTED", to = "SCHEDULED", by = TransitionBy.OWNER)
    public Pickup schedule(final String slot) {

        return new Pickup(id, address, sender, carrier, slot, PickupStatus.SCHEDULED);
    }

    /**
     * Records the carrier collecting a scheduled pickup; only the carrier may.
     *
     * @return The collected pickup.
     */
    @Transition(from = "SCHEDULED", to = "COLLECTED", by = TransitionBy.PARTY)
    public Pickup collect() {

        return new Pickup(id, address, sender, carrier, window, PickupStatus.COLLECTED);
    }
}
