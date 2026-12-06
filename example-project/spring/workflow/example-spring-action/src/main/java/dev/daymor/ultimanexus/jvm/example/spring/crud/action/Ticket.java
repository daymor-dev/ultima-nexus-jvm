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

package dev.daymor.ultimanexus.jvm.example.spring.crud.action;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Transition;

/**
 * Ticket entity showcasing business actions in isolation.
 *
 * <p>
 * {@link Action} exposes the {@code retitle} self-mutation as
 * {@code POST /tickets/{id}/retitle} alongside the generated CRUD stack, so a
 * custom business operation is a first-class endpoint — with nothing else in
 * the app to distract from the action feature.
 * </p>
 *
 * <p>
 * The {@code status} field is a {@link StateMachine}: only the {@code close}
 * and {@code reopen} transitions move it. A business action may change any
 * other field, but never the state — {@code forceClose} tries to, and is
 * refused with {@code 409 Conflict} while the stored ticket stays exactly as
 * it was.
 * </p>
 *
 * {@snippet :
 *
 * Ticket ticket = new Ticket(null, "Bug report", TicketStatus.OPEN);
 * }
 *
 * @param  id      The unique identifier.
 * @param  subject The ticket subject (non-nullable).
 * @param  status  The lifecycle status driven by the state machine.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID,
    CrudOperation.UPDATE_BY_ID, CrudOperation.DELETE_BY_ID
})
@StateMachine(field = "status", initial = "OPEN")
@Transition(from = "OPEN", on = "close", to = "CLOSED")
@Transition(from = "CLOSED", on = "reopen", to = "OPEN")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Ticket(@Nullable UUID id, String subject, TicketStatus status) {

    /**
     * Retitles the ticket — a self-mutation business action returning a copy
     * carrying {@code newSubject} and the unchanged status.
     *
     * @param  newSubject The replacement subject.
     * @return            A ticket carrying {@code newSubject}.
     */
    @Action
    public Ticket retitle(final String newSubject) {

        return new Ticket(id, newSubject, status);
    }

    /**
     * Tries to close the ticket from a business action. The state machine owns
     * {@code status}, so the framework refuses this action with
     * {@code 409 Conflict} and writes nothing — the {@code close} transition
     * is the way to close a ticket.
     *
     * @return A closed copy of this ticket, which the framework refuses to
     *         store.
     */
    @Action
    public Ticket forceClose() {

        return new Ticket(id, subject, TicketStatus.CLOSED);
    }
}
