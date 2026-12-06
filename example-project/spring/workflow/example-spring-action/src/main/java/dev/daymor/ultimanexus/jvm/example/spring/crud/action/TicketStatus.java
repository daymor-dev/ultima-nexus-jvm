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

/**
 * The lifecycle status of a ticket, driven by the generated state machine.
 *
 * <p>
 * The {@code Ticket} entity's {@code status} field is a state machine over
 * these constants: only the generated {@code close} and {@code reopen}
 * transitions move it, never a business action.
 * </p>
 *
 * {@snippet :
 *
 * TicketStatus status = TicketStatus.OPEN;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum TicketStatus {

    /** An open ticket, being worked on. */
    OPEN,

    /** A closed ticket. */
    CLOSED
}
