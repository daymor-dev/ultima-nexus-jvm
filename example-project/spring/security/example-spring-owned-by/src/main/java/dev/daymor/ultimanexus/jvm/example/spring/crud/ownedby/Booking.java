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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Transition;
import dev.daymor.ultimanexus.jvm.annotation.TransitionBy;

/**
 * A booking a requester asks an approver for, moved through its lifecycle by transitions that are methods of the
 * record.
 *
 * <p>
 * The booking is owned by its requester and names an approver as the second subject, so each transition is reserved to
 * one of the two: only the requester schedules a slot ({@code by = OWNER}) and only the approver confirms it
 * ({@code by = PARTY}). Both transitions carry their effect in a method, which is the case the generated use-case unit
 * test of an owned entity covers: the use case runs inside the party its transition is reserved to, and a user who is
 * neither party gets {@code 404} and leaves the row unchanged ({@code BookingTransitionFT}).
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/bookings/{id}/schedule {"slot":"morning"} as the requester -> 200, status SCHEDULED
 * // POST /api/bookings/{id}/confirm as the approver -> 200, status CONFIRMED
 * }
 *
 * @param  id        The unique identifier.
 * @param  topic     What the booking is for.
 * @param  requester The user who owns the booking, stamped from the caller when the request names none.
 * @param  approver  The second subject, who confirms the slot.
 * @param  slot      The slot the requester scheduled, absent until then.
 * @param  status    The lifecycle state, server-owned.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJdbc
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "requester", sharedReadable = false, alsoReadableBy = "approver")
@StateMachine(field = "status", initial = "REQUESTED")
@GenerateTests(
    functional = false,
    frontendLogic = false,
    frontendRender = false,
    frontendFullstack = false,
    profile = @TestProfile(activeProfiles = "test"))
public record Booking(
    @Nullable UUID id,

    String topic,

    @Nullable String requester,

    String approver,

    @Nullable String slot,

    BookingStatus status) {

    /**
     * Schedules a requested booking for a slot; only the requester may.
     *
     * @param  newSlot The slot the approver is asked to confirm.
     * @return         The scheduled booking.
     */
    @Transition(from = "REQUESTED", to = "SCHEDULED", by = TransitionBy.OWNER)
    public Booking schedule(final String newSlot) {

        return new Booking(id, topic, requester, approver, newSlot, BookingStatus.SCHEDULED);
    }

    /**
     * Confirms a scheduled booking; only the approver may.
     *
     * @return The confirmed booking.
     */
    @Transition(from = "SCHEDULED", to = "CONFIRMED", by = TransitionBy.PARTY)
    public Booking confirm() {

        return new Booking(id, topic, requester, approver, slot, BookingStatus.CONFIRMED);
    }
}
