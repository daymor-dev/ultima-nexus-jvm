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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Container for repeated {@link Transition} declarations on a
 * {@link StateMachine} entity type.
 *
 * <p>
 * Java synthesises this container when more than one type-level
 * {@code @Transition} is declared on the same entity; it is not written
 * by hand. Declaring several pure-state-change transitions on the type is
 * the supported way to lay out the whole graph in one place alongside the
 * method-level transitions that carry effects.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @StateMachine(field = "status")
 * @Transition(from = "DRAFT", on = "open", to = "OPEN")
 * @Transition(from = "OPEN", on = "close", to = "CLOSED")
 * public record Ticket(@Nullable UUID id, TicketStatus status) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Transition
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Transitions {

    /**
     * The repeated transition declarations on the entity type.
     *
     * @return the type-level transitions
     */
    Transition[] value();
}
