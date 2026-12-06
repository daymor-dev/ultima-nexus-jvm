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

package dev.daymor.ultimanexus.jvm.adapter.input.writable;

import java.io.Serializable;
import java.util.function.Predicate;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.AsyncAdaptation;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for partially updating an entity by its identifier
 * using any of the three {@link Patch} representations (partial DTO,
 * RFC 7396 merge patch, or RFC 6902 JSON patch).
 *
 * <p>
 * The adapter delegates the load + apply + persist sequence to
 * {@link InputPortApplyPatchById}, which executes all three steps
 * inside a single read-write transaction. The split keeps the
 * patch-content carrier ({@code Patch}) physically separate from
 * the domain model ({@code M}) — each strategy stays free to
 * evolve its parser shape without breaking the input port contract
 * — and the single-transaction guarantee keeps lazy JPA collections
 * attached while the per-entity {@link PatchApplier} traverses
 * them.
 * </p>
 *
 * <p>
 * Implementations supply the four cross-cutting collaborators:
 * </p>
 * <ul>
 * <li>{@link #getInputPortApplyPatchById()} — the transactional
 * find + dispatch + persist bundle.</li>
 * <li>{@link #getPatchApplier()} — the per-entity merger.</li>
 * <li>{@link #patchByIdInputAdapters()} — to map the raw inbound
 * identifier to its adapted form.</li>
 * <li>{@link #patchByIdOutputAdapters()} — to map the merged model
 * to the response shape.</li>
 * </ul>
 *
 * {@snippet :
 * @Component
 * public class CompanyPatchInputAdapter implements InputAdapterPatchById<UUID, UUID, Company, ResponseEntity<?>> {
 *
 *     private final CompanyService service;
 *
 *     private final CompanyPatchApplier applier;
 *
 *     // ... constructor + accessors returning the dependencies ...
 *
 *     @Override
 *     public Adaptable<UUID, UUID, ResponseEntity<?>> patchByIdInputAdapters() {
 *
 *         return Adaptable.identity();
 *     }
 *
 *     @Override
 *     public Adaptable<Company, ResponseEntity<?>, ResponseEntity<?>> patchByIdOutputAdapters() {
 *
 *         return ResponseEntityAdapter.ok();
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The output type.
 * @author             Malcolm Rozé
 * @see                Patch
 * @see                PatchApplier
 * @see                InputPortApplyPatchById
 * @since              0.9.0
 */
public interface InputAdapterPatchById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Returns the input port that loads the persisted target,
     * dispatches the patch, and persists the merged model inside a
     * single read-write transaction.
     *
     * @return The input port (never {@code null}).
     */
    InputPortApplyPatchById<I_ADAPTED, M> getInputPortApplyPatchById();

    /**
     * Returns the per-entity {@link PatchApplier} that merges the
     * patch into the loaded target.
     *
     * @return The applier (never {@code null}).
     */
    PatchApplier<M> getPatchApplier();

    /**
     * Returns the {@link Adaptable} chain that maps the inbound
     * identifier to its adapted form.
     *
     * @return The id adapter (never {@code null}).
     */
    Adaptable<I, I_ADAPTED, OUT> patchByIdInputAdapters();

    /**
     * Returns the {@link Adaptable} chain that maps the merged
     * model to the response shape.
     *
     * @return The output adapter (never {@code null}).
     */
    Adaptable<M, OUT, OUT> patchByIdOutputAdapters();

    /**
     * Delegates to
     * {@link InputPortApplyPatchById#applyPatchById(Comparable, Patch, PatchApplier, Predicate)}
     * to load the persisted target, evaluate the conditional-request
     * precondition, apply the {@link Patch} via the per-entity
     * {@link PatchApplier}, and persist the merged result — all
     * inside a single read-write transaction.
     *
     * @param  id                          The adapted id of the
     *                                     target.
     * @param  patch                       The parsed patch carrier.
     * @param  precondition                The post-load guard
     *                                     (typically derived from
     *                                     {@code If-Match} /
     *                                     {@code If-Unmodified-Since}
     *                                     headers).
     * @return                             The persisted, merged
     *                                     model.
     * @throws NotFoundException           If no entity exists for
     *                                     the given id.
     * @throws PreconditionFailedException If the precondition fails
     *                                     against the loaded entity.
     */
    default M patchModelById(final I_ADAPTED id, final Patch patch, final Predicate<VersionSnapshot> precondition) {

        return getInputPortApplyPatchById().applyPatchById(id, patch, getPatchApplier(), precondition);
    }

    /**
     * Patches an entity with the specified ID against the parsed
     * {@link Patch}. Convenience overload equivalent to calling
     * {@link #patchById(Comparable, Patch, Predicate)} with an
     * always-{@code true} precondition.
     *
     * @param  id    The raw inbound id.
     * @param  patch The parsed patch carrier.
     * @return       An output of type {@code OUT}.
     */
    default OUT patchById(final I id, final Patch patch) {

        return patchById(id, patch, model -> true);
    }

    /**
     * Patches an entity with the specified ID against the parsed
     * {@link Patch}, evaluating a conditional-request precondition
     * against the loaded entity before applying the patch. The raw
     * id is adapted via {@link #patchByIdInputAdapters()}, the
     * merged result is adapted via
     * {@link #patchByIdOutputAdapters()}.
     *
     * @param  id           The raw inbound id.
     * @param  patch        The parsed patch carrier.
     * @param  precondition The post-load guard (typically derived
     *                      from {@code If-Match} /
     *                      {@code If-Unmodified-Since} headers).
     * @return              An output of type {@code OUT}.
     */
    default OUT patchById(final I id, final Patch patch, final Predicate<VersionSnapshot> precondition) {

        return Adaptable.adaptProcess(id, patchByIdInputAdapters(), patchByIdOutputAdapters(),
            adaptedId -> patchModelById(adaptedId, patch, precondition));
    }

    /**
     * Patches an object asynchronously-friendly: adapts the id and applies
     * the already-parsed {@link Patch}, returning the patched model without
     * the output adapter.
     *
     * <p>
     * The byte payload is parsed into the {@link Patch} on the request
     * thread; this request-context-free variant then runs the id adaptation
     * and the merge off the request thread. The patched model is the
     * asynchronous job's result, and the input adapter's stop branch
     * surfaces as the job's failure.
     * </p>
     *
     * @param  id    The raw inbound id.
     * @param  patch The parsed patch carrier.
     * @return       The patched model.
     */
    default M patchModelByIdFrom(final I id, final Patch patch) {

        return patchByIdInputAdapters().adapt(id)
            .fold(adaptedId -> patchModelById(adaptedId, patch, model -> true), AsyncAdaptation::stopped);
    }
}
