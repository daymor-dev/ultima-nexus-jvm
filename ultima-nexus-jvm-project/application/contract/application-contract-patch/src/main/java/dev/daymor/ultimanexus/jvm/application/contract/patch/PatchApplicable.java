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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import java.io.Serializable;
import java.util.function.Predicate;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Contract for applying a {@link Patch} to an entity loaded by its
 * identifier.
 *
 * <p>
 * {@code PatchApplicable} is a write-side contract in the Ultima
 * Nexus hexagonal architecture. It defines the abstract use case
 * "load the entity at this id, apply the patch, persist the
 * result" as a single operation. Bundling the load + apply +
 * persist sequence into one method lets bindings that wrap the
 * call in a transaction (the framework's {@code ServicePatchById},
 * for example) keep the loaded target attached for the duration of
 * the dispatch — so per-entity {@link PatchApplier} traversals
 * over lazy JPA collections succeed.
 * </p>
 *
 * <p>
 * Input ports and application services implement this interface
 * to expose a "patch by id" capability. The model parameter
 * {@code M} is bounded by {@link Identifiable} because the
 * contract loads the target by id and the per-entity
 * {@link PatchApplier} operates on identifiable models.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends PatchApplicable<UUID, Company> {
 *
 *     @Override
 *     Company applyPatchById(UUID id, Patch patch, PatchApplier<Company> applier, Predicate<Company> precondition);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        Patch
 * @see        PatchApplier
 * @since      0.9.0
 */
public interface PatchApplicable<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Loads the entity identified by {@code id}, applies the
     * {@link Patch} via the supplied {@link PatchApplier}, and
     * persists the merged result.
     *
     * <p>
     * Convenience overload equivalent to calling
     * {@link #applyPatchById(Comparable, Patch, PatchApplier, Predicate)}
     * with an always-{@code true} precondition.
     * </p>
     *
     * @param  id      The id of the target.
     * @param  patch   The parsed patch carrier.
     * @param  applier The per-entity patch applier.
     * @return         The persisted, merged model.
     */
    default M applyPatchById(final I id, final Patch patch, final PatchApplier<M> applier) {

        return applyPatchById(id, patch, applier, snapshot -> true);
    }

    /**
     * Loads the entity identified by {@code id}, evaluates the
     * supplied {@link Predicate} against the loaded entity, and —
     * if the predicate passes — applies the {@link Patch} via the
     * supplied {@link PatchApplier} and persists the merged result.
     *
     * <p>
     * The predicate is the integration seam for RFC 7232
     * conditional requests: the controller layer parses
     * {@code If-Match} / {@code If-Unmodified-Since} headers into
     * a {@code Predicate<M>} that compares the inbound bound to
     * the loaded entity's {@code @Version} or last-modified
     * timestamp. When the predicate returns {@code false}, the
     * implementation raises {@link PreconditionFailedException} so
     * the controller layer can map it to HTTP 412.
     * </p>
     *
     * @param  id                          The id of the target.
     * @param  patch                       The parsed patch carrier.
     * @param  applier                     The per-entity patch
     *                                     applier.
     * @param  precondition                The post-load guard;
     *                                     {@code true} means
     *                                     proceed, {@code false}
     *                                     means abort with HTTP
     *                                     412.
     * @return                             The persisted, merged
     *                                     model.
     * @throws PreconditionFailedException When the precondition
     *                                     evaluates to {@code false}
     *                                     against the loaded entity.
     */
    M applyPatchById(I id, Patch patch, PatchApplier<M> applier, Predicate<VersionSnapshot> precondition);

    /**
     * Applies the {@link Patch} as
     * {@link #applyPatchById(Comparable, Patch, PatchApplier, Predicate)}
     * and returns the merged result paired with the freshness
     * coordinates captured in the same transaction, so a controller can
     * set proactive {@code ETag} / {@code Last-Modified} response
     * headers from a body that omits those persistence-side columns.
     * The default implementation pairs the merged model with an
     * {@linkplain VersionSnapshot#EMPTY empty} snapshot; bindings whose
     * body type omits the version / audit columns override it to read
     * the snapshot off the managed entity.
     *
     * @param  id           The id of the target.
     * @param  patch        The parsed patch carrier.
     * @param  applier      The per-entity patch applier.
     * @param  precondition The post-load guard.
     * @return              The persisted, merged model paired with its
     *                      freshness snapshot.
     */
    default VersionedResult<M> applyPatchByIdVersioned(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        return VersionedResult.of(applyPatchById(id, patch, applier, precondition));
    }
}
