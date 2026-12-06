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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import java.io.Serializable;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchDispatcher;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortLoadVersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for patching an entity by its
 * identifier, binding the {@link InputPortApplyPatchById} contract
 * with {@link Transactional} boundaries so the load + apply + persist
 * sequence runs inside a single read-write transaction.
 *
 * <p>
 * The interface applies {@code @Transactional(readOnly = true)} at
 * the type level and overrides
 * {@link #applyPatchById(Comparable, Patch, PatchApplier, Predicate)}
 * with a writable {@code @Transactional} so that the merged result
 * is persisted within a read-write transaction. Keeping the loaded
 * target attached for the duration of the patch dispatch is
 * essential — without this, lazy JPA collections (for example
 * {@code @ElementCollection}, {@code @OneToMany}) would be detached
 * by the time the per-entity {@link PatchApplier} traverses them,
 * raising {@code LazyInitializationException}.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class MyService implements ServicePatchById<Long, Item> {
 *
 *     // supply getOutputPortFindById(), getOutputPortSave(), getModelClass() ...
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        InputPortApplyPatchById
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServicePatchById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortApplyPatchById<I, M>, ServiceWriteGuarded<I, M> {

    /**
     * Returns the output port used to load the persisted target
     * before applying the patch.
     *
     * @return The output port (never {@code null}).
     */
    OutputPortFindById<I, M> getOutputPortFindById();

    /**
     * Returns the output port used to persist the merged result
     * of {@link #applyPatchById}. The save call is a straight
     * overwrite — the framework relies on the per-entity
     * {@link PatchApplier} (running just before this call within
     * the same transaction) to produce the post-patch model in
     * its entirety; null fields on the merged model are intended
     * to clear the corresponding columns and must be propagated
     * verbatim.
     *
     * @return The output port (never {@code null}).
     */
    OutputPortSave<M> getOutputPortSave();

    /**
     * Returns the model class — used to construct
     * {@link NotFoundException} diagnostics when the target id
     * does not resolve.
     *
     * @return The model class (never {@code null}).
     */
    Class<M> getModelClass();

    /**
     * Returns the output port used to load the target's freshness
     * coordinates ({@code @Version} / last-modified) for RFC 7232
     * conditional-PATCH evaluation. Returns {@code null} by default —
     * entities without optimistic locking or auditing have no
     * validators, so the precondition (when non-trivial) cannot pass
     * and the default need not supply a port.
     *
     * @return The version-snapshot output port, or {@code null} when
     *         the entity has no conditional-request validators.
     */
    @Nullable
    default OutputPortLoadVersionSnapshot<I> getOutputPortLoadVersionSnapshot() {

        return null;
    }

    /**
     * Applies a patch with no precondition, in a writable transaction.
     *
     * <p>
     * Redeclared so a caller of this overload — a message or command-line
     * patch — runs inside the transaction: the port's default reaches the
     * four-argument form on {@code this}, which bypasses the proxy that opens
     * the transaction, and the row would load detached, failing on its first
     * lazy association.
     * </p>
     *
     * {@snippet :
     *
     * Order patched = orderService.applyPatchById(id, MergeDtoPatch.of(partial), orderPatchApplier);
     * }
     *
     * @param  id      the identifier of the row to patch.
     * @param  patch   the patch document.
     * @param  applier applies the patch to the loaded row.
     * @return         the saved row.
     */
    @Override
    @Transactional
    default M applyPatchById(final I id, final Patch patch, final PatchApplier<M> applier) {

        return applyPatchById(id, patch, applier, snapshot -> true);
    }

    @Override
    @Transactional
    default M applyPatchById(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        return getOutputPortSave().save(checkedPatch(id, patch, applier, precondition));
    }

    @Override
    @Transactional
    default VersionedResult<M> applyPatchByIdVersioned(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        return getOutputPortSave().saveVersioned(checkedPatch(id, patch, applier, precondition));
    }

    private M checkedPatch(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        final M merged = mergedPatch(id, patch, applier, precondition);

        checkWrite(new WriteAttempt.Update<>(merged));
        return merged;
    }

    /**
     * Loads the row, checks the precondition and returns the patch applied to it,
     * ready to store.
     *
     * <p>
     * The one step both patch flavours share, and the one an entity that decides
     * more about a patched row — who owns it — refines before it is stored.
     * </p>
     *
     * @param  id           The ID of the row to patch.
     * @param  patch        The patch document.
     * @param  applier      Applies the patch to the loaded row.
     * @param  precondition The conditional-request precondition the row must meet.
     * @return              The patched row, not yet stored.
     */
    default M mergedPatch(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        final M target
            = getOutputPortFindById().findById(id).orElseThrow(() -> new NotFoundException(getModelClass(), id));

        final OutputPortLoadVersionSnapshot<I> snapshotPort = getOutputPortLoadVersionSnapshot();
        VersionSnapshot snapshot = VersionSnapshot.EMPTY;

        if (snapshotPort != null) {

            snapshot = snapshotPort.loadVersionSnapshot(id).orElse(VersionSnapshot.EMPTY);
        }

        if (!precondition.test(snapshot)) {

            throw new PreconditionFailedException("Conditional-request precondition failed for entity "
                + getModelClass().getSimpleName()
                + " with id "
                + id);
        }

        return PatchDispatcher.dispatch(patch, target, applier);
    }
}
