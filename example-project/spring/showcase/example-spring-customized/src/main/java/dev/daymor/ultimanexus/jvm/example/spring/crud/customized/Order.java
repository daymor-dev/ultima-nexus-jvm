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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.Export;
import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.ExposeStream;
import dev.daymor.ultimanexus.jvm.annotation.FrontendDataAccess;
import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.Transition;
import dev.daymor.ultimanexus.jvm.annotation.UiAction;

/**
 * Lifecycle-managed order, the showcase for the framework state machine.
 *
 * <p>
 * {@code @StateMachine(field = "status")} names the enum field the lifecycle
 * graph drives; {@code history = true} appends an audit row to the shared
 * {@code transition_history} table on every committed transition. The graph
 * is declared two ways: the method-level {@code @Transition} on
 * {@link #submit()} and {@link #ship()} ties each edge to the business method
 * carrying its effect (the event defaults to the method name), and a
 * class-level {@code @Transition} declares the pure {@code cancel} and
 * {@code archive} state changes the framework performs itself with no method.
 * {@code ship} is guarded by the {@link #paid()} predicate, so the framework
 * refuses the transition with a {@code 409 Conflict} when the order is not
 * paid.
 * </p>
 *
 * <p>
 * Because the entity carries {@code @Events}, each committed transition also
 * publishes an {@code OrderTransitionedEvent}. The generated surface exposes
 * {@code POST /orders/{id}/submit}, {@code POST /orders/{id}/ship},
 * {@code POST /orders/{id}/cancel}, {@code POST /orders/{id}/archive}, and
 * {@code GET /orders/{id}/transitions} (the events legal from the current
 * state), with state-conditional HATEOAS links on every order representation.
 * </p>
 *
 * <p>
 * {@code @GenerateClient} additionally emits an {@code OrderClient} covering
 * that whole surface: the base CRUD calls, {@code submit()} / {@code ship()} as
 * the method-level transition actions, {@code cancel(id)} / {@code archive(id)}
 * as the type-level fire methods, and {@code availableTransitions(id)} probing
 * the events legal from the current state — every method built from the same
 * internal model that drives the controllers, so the client never drifts from
 * the server.
 * </p>
 *
 * <p>
 * {@code @Export} additionally offers the order list as a download: the same
 * declaration emits a {@code GET /orders/export.csv} endpoint, a download
 * control on the generated Vaadin list view, and an {@code exportCsv} method
 * on the typed client — one annotation covering all three surfaces.
 * </p>
 *
 * <p>
 * {@code @GenerateFrontend(dataAccess = CLIENT, backends = "vaadin")} emits a
 * Vaadin list-and-form view pair over the {@code OrderClient}: the list adds a
 * Transitions column (a button per event legal from each row's state) and an
 * Actions column (a button for the no-argument {@link #markPaid()} business
 * action), so the lifecycle and the action surface render as controls without
 * hand-written UI.
 * </p>
 *
 * {@snippet :
 *
 * Order order = Order.builder().reference("ORD-1").status(OrderStatus.DRAFT).paid(false).build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The human-facing order reference.
 * @param  status    The lifecycle state the state machine drives.
 * @param  paid      Whether the order has been paid — the {@code ship} guard.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID,
    CrudOperation.UPDATE_BY_ID, CrudOperation.DELETE_BY_ID
}, entity = @EntityConfig(versioned = true, auditable = true))
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateClient(service = "order")
@GenerateFrontend(dataAccess = FrontendDataAccess.CLIENT, backends = "vaadin", live = true)
@Export(formats = ExportFormat.CSV)
@Queryable(filterable = true, hateoas = true)
@Events
@ExposeStream
@StateMachine(field = "status", history = true)
@Transition(from = "DRAFT", on = "cancel", to = "CANCELLED")
@Transition(from = "SHIPPED", on = "archive", to = "ARCHIVED")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Order(@Nullable UUID id, @NotBlank String reference, OrderStatus status, boolean paid) {

    /**
     * Submits a draft order — the {@code DRAFT -> SUBMITTED} transition. The
     * method carries the event's effect; the framework enforces that the
     * order is in {@code DRAFT} before applying it.
     *
     * @return the submitted order.
     */
    @Transition(from = "DRAFT", to = "SUBMITTED")
    public Order submit() {

        return new Order(id, reference, OrderStatus.SUBMITTED, paid);
    }

    /**
     * Ships a submitted order — the {@code SUBMITTED -> SHIPPED} transition,
     * guarded by {@link #paid()}. The framework refuses the transition with a
     * {@code 409 Conflict} when the order is unpaid, before the method runs.
     *
     * @return the shipped order.
     */
    @Transition(from = "SUBMITTED", to = "SHIPPED", guard = "paid")
    public Order ship() {

        return new Order(id, reference, OrderStatus.SHIPPED, paid);
    }

    /**
     * Marks the order paid — a no-argument, single-target business action
     * distinct from the lifecycle transitions. Because it takes no argument and
     * operates on one order, the generated Vaadin frontend surfaces it as a
     * per-row action button; the typed client exposes it as
     * {@code POST /orders/{id}/mark-paid}. {@link UiAction} states how that
     * button reads and that it confirms first — wording the generator could not
     * derive from the method name, and a confirmation it could not infer.
     *
     * @return the paid order.
     */
    @Action
    @UiAction(label = "Mark as paid", confirm = true)
    public Order markPaid() {

        return new Order(id, reference, status, true);
    }
}
