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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Compile-time precondition: a {@code @StateMachine} entity must read its rows
 * by id and persist through a relational store ({@code @PersistJpa}, {@code @PersistJooq}, or
 * the reactive {@code @PersistR2dbc}).
 *
 * <p>
 * Every lifecycle transition is a load → guard → mutate → save: the
 * generated use case reads the entity's current state from its store, refuses
 * the event when it is not legal from that state, applies the change, and
 * saves it. A blocking store ({@code @PersistJpa} / {@code @PersistJooq})
 * drives this over the blocking output ports; the reactive R2DBC store drives
 * the same shape over the reactive output ports, inside a Reactor pipeline.
 * Only a <strong>store-free</strong> output adapter ({@code @CallHttp} or a
 * messaging producer) cannot support it: its read side is stripped to a
 * write-only surface, so there is no current state to guard against, and the
 * generated use case would reference a load port the adapter does not
 * implement.
 * </p>
 *
 * <p>
 * This precondition catches the store-free combination at compile time with an
 * actionable message instead of letting it fail later as an unresolved-symbol
 * error in generated code. A guarded transition therefore requires a
 * relational store.
 * </p>
 *
 * <p>
 * The entity must also read its rows by id ({@code FIND_BY_ID} or
 * {@code PATCH_BY_ID}): a transition loads the row it moves, and a full
 * replacement loads the stored row to keep its state, since the state changes
 * only through a transition.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = StateMachinePrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    StackPreconditions
 * @since  0.9.0
 */
public final class StateMachinePrecondition {

    /** Opening of every diagnostic this precondition reports, followed by the entity name. */
    private static final String MESSAGE_PREFIX = "@StateMachine on entity ";

    private StateMachinePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a {@code @StateMachine} entity carries a relational store
     * and reads its rows by id.
     *
     * <p>
     * For an entity that declares no state machine the check is inert and
     * returns {@code true}. Otherwise the entity must persist through a
     * relational store ({@code @PersistJpa} / {@code @PersistJooq} /
     * {@code @PersistR2dbc}) and expose {@code FIND_BY_ID} or
     * {@code PATCH_BY_ID}; each unmet requirement emits an error anchored on
     * {@code origin}, and the check returns {@code false}.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the entity declares no state machine
     *                     or meets both requirements; {@code false} otherwise.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        if (!metadata.hasStateMachine()) {

            return true;
        }
        final boolean storeOk = requiresRelationalStore(metadata, origin, environment);
        final boolean readOk = requiresReadById(metadata, origin, environment);
        final boolean partiesOk = reservesOnlyToDeclaredParties(metadata, origin, environment);
        return storeOk && readOk && partiesOk;
    }

    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    private static boolean reservesOnlyToDeclaredParties(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        boolean valid = true;

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (!transition.reservedToParty()) {

                continue;
            }

            if (!metadata.ownership().twoParty()) {

                environment.error(MESSAGE_PREFIX
                    + metadata.entitySimpleName()
                    + " reserves the transition '"
                    + transition.event()
                    + "' to a party (by = "
                    + transition.by()
                    + "), which needs an entity declaring @OwnedBy(alsoReadableBy = ...): "
                    + "without a second subject there is no other party.", origin);
                valid = false;
            }
        }
        return valid;
    }

    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    private static boolean requiresReadById(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        if (metadata.operations().hasFindById() || metadata.operations().hasPatchById()) {

            return true;
        }
        environment.error(MESSAGE_PREFIX
            + metadata.entitySimpleName()
            + " requires CrudOperation.FIND_BY_ID (or PATCH_BY_ID) in its operations: a transition, and a "
            + "replacement that keeps the stored state, both load the entity by id before they write. Add "
            + "CrudOperation.FIND_BY_ID to the operations.", origin);
        return false;
    }

    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    private static boolean requiresRelationalStore(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        if (hasRelationalStore(metadata)) {

            return true;
        }
        environment.error(MESSAGE_PREFIX
            + metadata.entitySimpleName()
            + " requires a relational store (@PersistJpa, @PersistJooq, or @PersistR2dbc): a guarded transition "
            + "loads the entity, reads its current state, and saves the change over its output ports. A store-free "
            + "output adapter (@CallHttp or a messaging producer) has no state to read — there is no current state "
            + "to guard against. Persist the entity through @PersistJpa, @PersistJooq, or @PersistR2dbc, or drop "
            + "@StateMachine.", origin);
        return false;
    }

    private static boolean hasRelationalStore(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasRelationalStore();
    }
}
