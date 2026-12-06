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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port patching one row of an owned entity, taking the caller's scope as an
 * argument.
 *
 * <p>
 * A patch reads a row and then writes it, so both halves have to narrow on the same scope.
 * Scoping only the load would let a caller discover they cannot see a row and still
 * overwrite it; scoping only the write would disclose its contents through the precondition
 * check. Taking one scope for the whole operation is what makes the two agree.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> patched = port.applyPatchById(scope, id, patch, applier, precondition);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortApplyPatchById
 * @since      0.9.0
 */
public interface ReactiveInputPortApplyPatchByIdOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveInputPortApplyPatchById<I, M> {

    /**
     * Denies the operation when no scope was supplied.
     *
     * <p>
     * The inherited unscoped signature stays callable and resolves to the closed scope, so a
     * call site that has not been taught to pass a scope changes nothing rather than changing
     * a row it cannot see.
     * </p>
     *
     * @param  id           The id of the target.
     * @param  patch        The parsed patch carrier.
     * @param  applier      The per-entity patch applier.
     * @param  precondition The post-load guard.
     * @return              A publisher reporting the row as absent.
     */
    @Override
    default Flow.Publisher<M> applyPatchById(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        return applyPatchById(OwnershipScope.closed(), id, patch, applier, precondition);
    }

    /**
     * Loads, merges and saves the row when the caller may change it.
     *
     * @param  scope        The caller's resolved scope.
     * @param  id           The id of the target.
     * @param  patch        The parsed patch carrier.
     * @param  applier      The per-entity patch applier.
     * @param  precondition The post-load guard.
     * @return              A publisher emitting the single merged model, or an error
     *                      signal.
     */
    @Override
    Flow.Publisher<M> applyPatchById(
        OwnershipScope scope, I id, Patch patch, PatchApplier<M> applier, Predicate<VersionSnapshot> precondition);
}
