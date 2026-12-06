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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;
import java.util.function.Predicate;

import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for partially updating an entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking apply-patch-by-id input port. It is a
 * peer rather than a subtype because the blocking contract returns the merged
 * model directly, while every reactive result is a {@link Flow.Publisher} —
 * the two signatures cannot be reconciled on one interface.
 * </p>
 *
 * <p>
 * The {@link Patch} carrier, the per-entity {@link PatchApplier}, and the
 * {@link VersionSnapshot} precondition are the same transport-neutral types
 * the blocking stack uses, so the wire formats (RFC 7396 merge-patch, RFC
 * 6902 JSON-Patch, partial-DTO) and the per-entity merge semantics are shared
 * verbatim between the two stacks; only the composition is reactive.
 * </p>
 *
 * <p>
 * The load, apply, and persist steps are composed on a single publisher so a
 * reactive transaction can span the whole sequence, and the returned
 * publisher signals {@link PreconditionFailedException} when the precondition
 * rejects the loaded snapshot.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> patched = reactiveInputPortApplyPatchById.applyPatchById(id, patch, applier, precondition);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        Patch
 * @see        PatchApplier
 * @since      0.9.0
 */
public interface ReactiveInputPortApplyPatchById<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Loads the entity, applies the patch, and persists the merged result
     * reactively, guarding the write with the supplied precondition.
     *
     * @param  id           The id of the target.
     * @param  patch        The parsed patch carrier.
     * @param  applier      The per-entity patch applier.
     * @param  precondition The post-load guard; {@code false} aborts the
     *                      write with a {@link PreconditionFailedException}
     *                      signal.
     * @return              A publisher emitting the single merged model, or
     *                      an error when the id addresses no row or the
     *                      precondition rejects it.
     */
    Flow.Publisher<M>
        applyPatchById(I id, Patch patch, PatchApplier<M> applier, Predicate<VersionSnapshot> precondition);

    /**
     * Loads, merges and saves the row, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope, which keeps the decision in the port
     * rather than in a branch at every controller.
     * </p>
     *
     * @param  scope        The caller's resolved scope, unused here.
     * @param  id           The id of the target.
     * @param  patch        The parsed patch carrier.
     * @param  applier      The per-entity patch applier.
     * @param  precondition The post-load guard.
     * @return              A publisher emitting the single merged model.
     */
    default Flow.Publisher<M> applyPatchById(
        final OwnershipScope scope, final I id, final Patch patch, final PatchApplier<M> applier,
        final Predicate<VersionSnapshot> precondition) {

        return applyPatchById(id, patch, applier, precondition);
    }
}
