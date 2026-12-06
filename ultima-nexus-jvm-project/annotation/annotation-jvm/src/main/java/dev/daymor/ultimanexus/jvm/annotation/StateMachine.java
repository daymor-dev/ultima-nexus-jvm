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
 * Declares that a {@code @GenerateStack} entity has an explicit lifecycle
 * state machine driven by guarded transitions.
 *
 * <p>
 * The framework turns the entity's lifecycle into a deterministic
 * {@code (currentState, event) -> nextState} graph and generates the
 * guarded transitions across every transport the entity exposes: a REST
 * sub-resource per event ({@code POST /orders/{id}/submit}), the legal
 * next events at {@code GET /orders/{id}/transitions}, a messaging command
 * per event, and a domain event published on every accepted transition.
 * An illegal event — one with no transition from the current state, or
 * whose guard predicate fails — is refused with HTTP 409 Conflict.
 * </p>
 *
 * <p>
 * The state itself is a plain business enum the user writes and a normal
 * persisted column named by {@link #field()}; the framework never exposes
 * that column as a directly-writable field. The transition graph is
 * declared with {@link Transition}, placed either on the business method
 * that performs the transition (the method <em>is</em> the transition —
 * its body computes the new state and any side effects) or on the entity
 * type for a pure state change that needs no method.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @StateMachine(field = "status")
 * @Transition(from = "SUBMITTED", on = "cancel", to = "CANCELLED") // pure, no method
 * public record Order(@Nullable UUID id, OrderStatus status, boolean paid) {
 *
 *     // Method carries the effect -> POST /orders/{id}/submit
 *     @Transition(from = "DRAFT", on = "submit", to = "SUBMITTED")
 *     public Order submit() {
 *
 *         return new Order(id, OrderStatus.SUBMITTED, paid);
 *     }
 *
 *     // Guarded -> POST /orders/{id}/ship returns 409 when not paid
 *     @Transition(from = "SUBMITTED", on = "ship", to = "SHIPPED", guard = "paid")
 *     public Order ship() {
 *
 *         return new Order(id, OrderStatus.SHIPPED, paid);
 *     }
 *
 *     // Pure predicate referenced by the guard above
 *     public boolean paid() {
 *
 *         return paid;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    Transition
 * @see    GenerateStack
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface StateMachine {

    /**
     * The name of the entity field holding the current state.
     *
     * <p>
     * Must name a record component (or field) whose type is the business
     * state enum. The framework reads it to evaluate the legal
     * transitions and writes it when a transition is accepted; it is
     * never exposed as a directly-settable field over any transport.
     * </p>
     *
     * @return the state field name
     */
    String field();

    /**
     * The state a new entity starts in.
     *
     * <p>
     * A create never takes the state from the client: the framework sets
     * it to this constant, and an update keeps the stored state, so the
     * transitions stay the only way to change it. When left empty, the
     * initial state is the single state that some transition leaves but
     * none enters — {@code DRAFT} in a {@code DRAFT -> SUBMITTED -> SHIPPED}
     * graph. A graph with no such state, or with several, is a compile
     * error that asks for this attribute.
     * </p>
     *
     * {@snippet :
     * @StateMachine(field = "status", initial = "DRAFT")
     * public record Order(@Nullable UUID id, OrderStatus status) {}
     * }
     *
     * @return the name of the initial state constant, or empty to derive it
     *         from the transition graph
     */
    String initial() default "";

    /**
     * Whether to persist an audit row for every accepted transition in
     * addition to the state column.
     *
     * <p>
     * Defaults to {@code false} — the state column alone records the
     * current state, which is enough for the common case. When
     * {@code true}, the framework also records each accepted transition
     * (from state, to state, event, timestamp, and the acting principal
     * when available) so the entity's full lifecycle history can be
     * queried.
     * </p>
     *
     * @return {@code true} to persist transition history
     */
    boolean history() default false;
}
