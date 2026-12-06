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

package dev.daymor.ultimanexus.jvm.processor.common.statemachine;

import org.jspecify.annotations.Nullable;

/**
 * One edge of a {@link StateMachineDescriptor} graph resolved from a
 * {@code @Transition} declaration.
 *
 * <p>
 * Records the source state, event, and target state as the enum-constant
 * names the user wrote, plus the optional guard predicate name. The
 * {@link #methodName()} links the edge to the business method that carries
 * its effect when the transition was declared on a method; it is
 * {@code null} for a type-level pure state change, where the framework
 * performs the state assignment itself with no user method.
 * </p>
 *
 * @param  from       the source state constant name (for example
 *                    {@code DRAFT}).
 * @param  event      the event name driving the transition — the REST
 *                    sub-resource segment and messaging command name.
 * @param  to         the target state constant name (for example
 *                    {@code SUBMITTED}).
 * @param  guard      the guard predicate name, or empty for an unguarded
 *                    transition.
 * @param  methodName the business method carrying the transition's effect,
 *                    or {@code null} for a type-level pure state change.
 * @param  handler    the name of the handler bean carrying the transition's side effect, or empty for none.
 * @param  internal   whether the transition is kept off the public surface (no route, no advertisement).
 * @param  by         the party of a two-party owned entity allowed to drive it: {@code EITHER}, {@code OWNER} or
 *                    {@code PARTY}.
 * @author            Malcolm Rozé
 * @see               StateMachineDescriptor
 * @since             0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record TransitionDescriptor(
    String from, String event, String to, String guard, @Nullable String methodName, String handler, boolean internal,
    String by) {

    /** The party value of a transition either party of a two-party entity may drive. */
    public static final String EITHER = "EITHER";

    /** The party value of a transition only the owner may drive. */
    public static final String OWNER = "OWNER";

    /** The party value of a transition only the second subject may drive. */
    public static final String PARTY = "PARTY";

    /**
     * Creates a transition either party may drive.
     *
     * @param from       the source state constant name.
     * @param event      the event name.
     * @param to         the target state constant name.
     * @param guard      the guard predicate name, or empty.
     * @param methodName the backing method name, or {@code null} for a type-level transition.
     * @param handler    the handler bean name, or empty.
     * @param internal   whether the transition is kept off the public surface.
     */
    public TransitionDescriptor(
        final String from, final String event, final String to, final String guard, final @Nullable String methodName,
        final String handler, final boolean internal) {

        this(from, event, to, guard, methodName, handler, internal, EITHER);
    }

    /**
     * Creates a transition with no handler that is part of the public surface.
     *
     * @param from       the source state constant name.
     * @param event      the event name.
     * @param to         the target state constant name.
     * @param guard      the guard predicate name, or empty.
     * @param methodName the backing method name, or {@code null} for a type-level transition.
     */
    public TransitionDescriptor(
        final String from, final String event, final String to, final String guard, final @Nullable String methodName) {

        this(from, event, to, guard, methodName, "", false);
    }

    /**
     * Returns whether only one party of a two-party owned entity may drive the transition.
     *
     * @return {@code true} when the transition is reserved to the owner or to the second subject.
     */
    public boolean reservedToParty() {

        return !EITHER.equals(by);
    }

    /**
     * Returns the {@code OwnershipScope} method that narrows the caller's scope to the rows this transition's party
     * may move: {@code ownerOnly}, {@code partyOnly}, or {@code transitionable} for either.
     *
     * @return the name of the narrowing method.
     */
    public String scopeMethod() {

        return switch (by) {

            case OWNER -> "ownerOnly";
            case PARTY -> "partyOnly";
            default -> "transitionable";
        };
    }

    /**
     * Returns whether a handler bean carries this transition's side effect.
     *
     * @return {@code true} when a handler is named.
     */
    public boolean hasHandler() {

        return !handler.isEmpty();
    }

    /**
     * Returns whether the transition's effect is carried by a business
     * method (as opposed to being a pure state change the framework
     * performs itself).
     *
     * @return {@code true} when a business method backs the transition.
     */
    public boolean hasMethod() {

        return methodName != null;
    }

    /**
     * Returns whether the transition is guarded by a predicate.
     *
     * @return {@code true} when a non-empty guard name is present.
     */
    public boolean isGuarded() {

        return !guard.isEmpty();
    }
}
