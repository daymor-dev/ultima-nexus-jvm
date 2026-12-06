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
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.StateMachine;
import dev.daymor.ultimanexus.jvm.annotation.Transition;

/**
 * Reactively persisted domain record carrying a lifecycle state machine,
 * proving the framework drives guarded transitions over the non-blocking
 * WebFlux + R2DBC stack exactly as it does over the blocking one.
 *
 * <p>
 * {@link StateMachine} names the {@code status} field; the {@code @Transition}s
 * declare the legal edges. A reactive guarded use case is generated per
 * transition — the type-level {@code cancel} and the method-backed
 * {@code submit} / {@code ship} — composing load, guard, mutate, and save over
 * the reactive output ports inside a Reactor pipeline. The reactive transitions
 * controller exposes {@code GET /shipments/{id}/transitions} and a
 * {@code POST /shipments/{id}/{event}} drive endpoint per transition, each
 * returning a {@code Mono}. An illegal or guard-rejected event surfaces the
 * {@code 409 Conflict} transition-rejected problem detail. Each transition is a compare-and-set on the
 * stored state, so of two concurrent callers driving the same event exactly one wins; and
 * {@code history = true} appends an audit row per transition in the transition's own R2DBC transaction,
 * with no {@code JdbcTemplate} in the application.
 * </p>
 *
 * {@snippet :
 *
 * Shipment shipment = Shipment.builder().reference("SHP-1").paid(true).build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The shipment reference (non-nullable).
 * @param  status    The lifecycle state, driven only through transition events.
 * @param  paid      Whether the shipment is paid — guards the {@code ship} event.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(functional = false, frontendLogic = false, frontendRender = false, frontendFullstack = false)
@ExposeReactiveRest
@PersistR2dbc
@StateMachine(field = "status", history = true)
@Transition(from = "DRAFT", on = "cancel", to = "CANCELLED")
public record Shipment(@Nullable UUID id, String reference, ShipmentStatus status, boolean paid) {

    /**
     * Submits a draft shipment for processing.
     *
     * @return the submitted shipment.
     */
    @Transition(from = "DRAFT", to = "SUBMITTED")
    public Shipment submit() {

        return new Shipment(id, reference, ShipmentStatus.SUBMITTED, paid);
    }

    /**
     * Dispatches a submitted shipment, permitted only when it is paid.
     *
     * @return the shipped shipment.
     */
    @Transition(from = "SUBMITTED", to = "SHIPPED", guard = "paid")
    public Shipment ship() {

        return new Shipment(id, reference, ShipmentStatus.SHIPPED, paid);
    }
}
