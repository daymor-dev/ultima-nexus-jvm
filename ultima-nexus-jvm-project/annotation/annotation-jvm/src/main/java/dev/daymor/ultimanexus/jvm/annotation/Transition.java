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
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares one edge of a {@link StateMachine} graph: from a state, on an
 * event, to a state, optionally guarded by a predicate.
 *
 * <p>
 * Place it on the business method that performs the transition — the
 * method's body computes the new entity (including the new state value)
 * and any side effects, exactly like a business {@link Action}. The event
 * name defaults to the method name, so {@code submit()} is the
 * {@code submit} event reached at {@code POST /orders/{id}/submit}. Place
 * it on the entity type instead (where it is {@link Repeatable}) for a
 * pure state change that needs no method: the framework performs the
 * state assignment itself, and the event name must be given explicitly.
 * </p>
 *
 * <p>
 * A transition is legal only when the entity's current state equals
 * {@link #from()} and, when a {@link #guard()} is named, that predicate
 * returns {@code true}. An event driven from any other state, or with a
 * failing guard, is refused with HTTP 409 Conflict — the framework never
 * lets a client set the state directly.
 * </p>
 *
 * {@snippet :
 * // On the method — the method body is the effect
 * @Transition(from = "SUBMITTED", on = "ship", to = "SHIPPED", guard = "paid")
 * public Order ship() {
 *
 *     return new Order(id, OrderStatus.SHIPPED, paid);
 * }
 *
 * // On the type — a pure state change with no method
 * @Transition(from = "SUBMITTED", on = "cancel", to = "CANCELLED")
 * }
 *
 * @author Malcolm Rozé
 * @see    StateMachine
 * @see    Transitions
 * @since  0.9.0
 */
@Target({
    ElementType.METHOD, ElementType.TYPE
})
@Retention(RetentionPolicy.CLASS)
@Repeatable(Transitions.class)
public @interface Transition {

    /**
     * The source state the transition is legal from, as the enum
     * constant name (for example {@code "DRAFT"}).
     *
     * @return the source state constant name
     */
    String from();

    /**
     * The target state the transition moves to, as the enum constant
     * name (for example {@code "SUBMITTED"}).
     *
     * @return the target state constant name
     */
    String to();

    /**
     * The event name that drives the transition — the REST sub-resource
     * segment and the messaging command name.
     *
     * <p>
     * When empty (the default), the event name is the method name for a
     * method-level transition. A type-level transition (a pure state
     * change with no method) must name the event explicitly.
     * </p>
     *
     * @return the event name, or empty to use the method name
     */
    String on() default "";

    /**
     * The name of a pure boolean predicate — a no-argument method or
     * field on the entity — that must return {@code true} for the
     * transition to be permitted.
     *
     * <p>
     * When empty (the default), the transition is unguarded and legal
     * from {@link #from()} unconditionally. A named guard like
     * {@code "paid"} resolves to the entity's {@code boolean paid()}
     * accessor (or {@code paid} component); it is a pure domain
     * predicate carrying no framework types.
     * </p>
     *
     * @return the guard predicate name, or empty for an unguarded
     *         transition
     */
    String guard() default "";

    /**
     * The name of a Spring bean implementing {@code TransitionHandler<Entity>} (or
     * {@code ReactiveTransitionHandler<Entity>} on a reactive entity) that carries this
     * transition's side effect.
     *
     * <p>
     * The generated use case calls the handler after the new state is written and before the
     * transaction commits, so whatever the handler writes through the same transaction commits
     * with the state change, and an exception it raises rolls the whole transition back (no
     * history row, no event). It runs for every way the transition is driven: the REST route, a
     * message, or an in-process call of the use case. When empty (the default), the transition
     * has no side effect beyond the state change.
     * </p>
     *
     * @return the handler bean name, or empty for none
     */
    String handler() default "";

    /**
     * Whether the transition is kept off the public surface.
     *
     * <p>
     * An {@code internal} transition has no REST drive endpoint, is not listed by
     * {@code GET /{id}/transitions} and gets no HATEOAS link, no client or frontend accessor and
     * no generated test call; only the application can drive it, through its generated use case
     * ({@code {Entity}{Event}UseCase}) or a message. Use it for an event a client must never
     * trigger by itself, such as a decision an administrator route applies in a hand-written
     * workflow. It is supported on type-level transitions (a method-backed transition is served
     * by the action surface); declaring it on a method is a compile error.
     * </p>
     *
     * @return {@code true} to keep the transition internal
     */
    boolean internal() default false;

    /**
     * Which party of a two-party owned entity may drive the transition.
     *
     * <p>
     * Only meaningful on an entity declaring {@link OwnedBy#alsoReadableBy()};
     * naming {@link TransitionBy#OWNER} or {@link TransitionBy#PARTY} on any
     * other entity is a compile error. Applies to the transitions declared on
     * the type; a transition backed by a business method ignores it, and naming
     * a party on one is a compile error.
     * </p>
     *
     * @return the party allowed to drive the transition, either by default
     */
    TransitionBy by() default TransitionBy.EITHER;
}
