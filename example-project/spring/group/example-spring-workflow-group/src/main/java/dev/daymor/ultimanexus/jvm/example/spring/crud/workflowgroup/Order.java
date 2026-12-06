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

package dev.daymor.ultimanexus.jvm.example.spring.crud.workflowgroup;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Transition;

/**
 * Order entity composing the workflow features on one stack.
 *
 * <p>
 * {@link StateMachine} makes {@code status} a guarded state machine with
 * history; each {@link Transition} — the class-level {@code cancel} /
 * {@code archive} and the method-level {@code submit} / {@code ship} — becomes
 * a transition endpoint; {@link Action} exposes {@code markPaid} as a custom
 * operation; and {@link Events} publishes a domain event on each write. Together
 * they show a stateful lifecycle whose transitions and actions emit events —
 * the workflow features composing rather than each in isolation.
 * </p>
 *
 * {@snippet :
 *
 * Order order = new Order(null, "ORD-1", OrderStatus.DRAFT, false);
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The order reference (non-nullable).
 * @param  status    The lifecycle status driven by the state machine.
 * @param  paid      Whether the order has been paid (guards {@code ship}).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID,
    CrudOperation.UPDATE_BY_ID, CrudOperation.DELETE_BY_ID
}, entity = @EntityConfig(versioned = true, auditable = true))
@Events
@StateMachine(field = "status", history = true)
@Transition(from = "DRAFT", on = "cancel", to = "CANCELLED")
@Transition(from = "SHIPPED", on = "archive", to = "ARCHIVED")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Order(@Nullable UUID id, @NotBlank String reference, OrderStatus status, boolean paid) {

    /**
     * Submits a draft order, advancing it to {@link OrderStatus#SUBMITTED}.
     *
     * @return A submitted copy of this order.
     */
    @Transition(from = "DRAFT", to = "SUBMITTED")
    public Order submit() {

        return new Order(id, reference, OrderStatus.SUBMITTED, paid);
    }

    /**
     * Ships a submitted order once paid, advancing it to
     * {@link OrderStatus#SHIPPED}.
     *
     * @return A shipped copy of this order.
     */
    @Transition(from = "SUBMITTED", to = "SHIPPED", guard = "paid")
    public Order ship() {

        return new Order(id, reference, OrderStatus.SHIPPED, paid);
    }

    /**
     * Marks the order paid — a custom business action.
     *
     * @return A paid copy of this order.
     */
    @Action
    public Order markPaid() {

        return new Order(id, reference, status, true);
    }
}
