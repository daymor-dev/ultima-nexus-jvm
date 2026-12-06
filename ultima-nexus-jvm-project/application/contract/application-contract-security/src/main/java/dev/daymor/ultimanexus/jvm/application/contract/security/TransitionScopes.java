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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Narrows the scope the blocking stores read and write with while a lifecycle transition runs, so the second
 * subject of a two-party entity can drive the transitions declared for them.
 *
 * <p>
 * A blocking output adapter takes no scope argument: it asks the entity's generated ownership bean, which
 * resolves the scope from the security context. A transition is the one write the second subject of an entity
 * ({@code alsoReadableBy}) may make, and which party may make it is declared per transition
 * ({@code @Transition(by = ...)}). The generated use case of such a transition runs inside
 * {@link #call(Party, Supplier)}, which tells the ownership bean to hand the adapter the transition's scope
 * instead of the read or writable one: the load and the compare-and-set write then reach exactly the rows the
 * transition's party may move, and everybody else gets the answer an absent row gives.
 * </p>
 *
 * <p>
 * The mode is thread-bound and restored when the call ends. Outside a transition nothing changes.
 * </p>
 *
 * {@snippet :
 *
 * Invoice moved = TransitionScopes.call(TransitionScopes.Party.PARTY, () -> port.updateByIdIf(id, expected, next));
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipScope#transitionable()
 * @since  0.9.0
 */
public final class TransitionScopes {

    /** The party the running transition is reserved to, {@code null} outside a transition. */
    private static final ThreadLocal<Party> CURRENT = new ThreadLocal<>();

    private TransitionScopes() {

        // Not instantiable
    }

    /** Who may drive a transition. */
    public enum Party {

        /** The owner or the second subject. */
        EITHER,

        /** The owner only. */
        OWNER,

        /** The second subject only. */
        PARTY
    }

    /**
     * Runs the action with the transition's party in force.
     *
     * @param  <T>    the action's result type.
     * @param  party  who may drive the transition.
     * @param  action the transition.
     * @return        what the action returned.
     */
    public static <T> T call(final Party party, final Supplier<T> action) {

        Objects.requireNonNull(party, "party");
        Objects.requireNonNull(action, "action");
        final Party outer = CURRENT.get();

        CURRENT.set(party);

        try {

            return action.get();
        } finally {

            if (outer == null) {

                CURRENT.remove();
            } else {

                CURRENT.set(outer);
            }
        }
    }

    /**
     * Whether a lifecycle transition of a two-party entity is running on this thread.
     *
     * <p>
     * A transition writes the row it loaded with its state changed and every reference untouched, and the second
     * subject cannot read the referenced row before the move (an invitee reads the shared row only once they
     * accepted). The references are checked by the writes that can change them, so a running transition skips the
     * check.
     * </p>
     *
     * @return {@code true} inside {@link #call(Party, Supplier)}.
     */
    public static boolean active() {

        return CURRENT.get() != null;
    }

    /**
     * The scope a read narrows with: unchanged outside a transition, the transition's scope inside one.
     *
     * @param  resolved the scope resolved for the caller.
     * @return          the scope to read with.
     */
    public static OwnershipScope read(final OwnershipScope resolved) {

        final Party party = CURRENT.get();

        if (party == null) {

            return resolved;
        }
        return transition(resolved, party);
    }

    /**
     * The scope a write narrows with: the writable rows outside a transition, the transition's scope inside one.
     *
     * @param  resolved the scope resolved for the caller.
     * @return          the scope to write with.
     */
    public static OwnershipScope writable(final OwnershipScope resolved) {

        final Party party = CURRENT.get();

        if (party == null) {

            return resolved.writable();
        }
        return transition(resolved, party);
    }

    private static OwnershipScope transition(final OwnershipScope resolved, final Party party) {

        return switch (party) {

            case OWNER -> resolved.ownerOnly();
            case PARTY -> resolved.partyOnly();
            case EITHER -> resolved.transitionable();
        };
    }
}
