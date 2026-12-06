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

package dev.daymor.ultimanexus.jvm.application.port.input.writable;

import java.io.Serializable;
import java.util.function.Predicate;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.writable.Restorable;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortLoadVersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortRestoreById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for restoring a soft-deleted entity by its
 * identifier.
 *
 * <p>
 * {@code InputPortRestoreById} provides a default implementation of the
 * {@link Restorable} contract, the inverse of
 * {@link InputPortDeleteById}. It loads the soft-deleted target's
 * freshness coordinates through
 * {@link #getOutputPortLoadVersionSnapshotForRestore()}, raising a
 * {@link NotFoundException} when no soft-deleted row exists, and only
 * then delegates the marker reset to {@link OutputPortRestoreById}.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class DraftService implements InputPortRestoreById<UUID, Draft> {
 *
 *     private final DraftOutputPort outputPort;
 *
 *     @Override
 *     public OutputPortRestoreById<UUID> getOutputPortRestoreById() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public Class<Draft> getModelClass() {
 *
 *         return Draft.class;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        Restorable
 * @see        InputPortDeleteById
 * @since      0.9.0
 */
public interface InputPortRestoreById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends Restorable<I> {

    /**
     * Gets the output port for restoring an object by its ID.
     *
     * @return The output port.
     */
    OutputPortRestoreById<I> getOutputPortRestoreById();

    /**
     * Gets the model class.
     *
     * @return The model class.
     */
    Class<M> getModelClass();

    /**
     * Returns the output port used to load the soft-deleted resource's
     * freshness coordinates ({@code @Version} / last-modified) so the
     * row's existence is confirmed and a precondition (RFC 7232
     * conditional requests) can be evaluated before the restore. Unlike
     * the read-side snapshot port, this one must see soft-deleted rows.
     *
     * @return The version-snapshot output port that includes
     *         soft-deleted rows.
     */
    OutputPortLoadVersionSnapshot<I> getOutputPortLoadVersionSnapshotForRestore();

    /**
     * Restore a soft-deleted {@link Identifiable} with the specified ID.
     *
     * <p>
     * Convenience overload equivalent to calling
     * {@link #restoreById(Comparable, Predicate)} with an
     * always-{@code true} precondition.
     * </p>
     *
     * @param  id                The ID of the {@link Identifiable} to
     *                           restore.
     * @throws NotFoundException If no soft-deleted {@link Identifiable}
     *                           with the specified ID exists.
     */
    @Override
    default void restoreById(final I id) {

        restoreById(id, ignored -> true);
    }

    /**
     * Restore a soft-deleted {@link Identifiable} with the specified ID,
     * evaluating a precondition against the persisted target before the
     * restore.
     *
     * <p>
     * The predicate is the integration seam for RFC 7232 conditional
     * requests: the controller layer parses {@code If-Match} /
     * {@code If-Unmodified-Since} headers into a
     * {@code Predicate<VersionSnapshot>} that compares the inbound bound
     * to the loaded entity's {@code @Version} or last-modified
     * timestamp. When the predicate returns {@code false}, this method
     * raises {@link PreconditionFailedException} so the controller layer
     * can map it to HTTP 412.
     * </p>
     *
     * @param  id                          The ID of the
     *                                     {@link Identifiable} to
     *                                     restore.
     * @param  precondition                The post-load guard;
     *                                     {@code true} means proceed,
     *                                     {@code false} means abort with
     *                                     HTTP 412.
     * @throws NotFoundException           If no soft-deleted
     *                                     {@link Identifiable} with the
     *                                     specified ID exists.
     * @throws PreconditionFailedException When the precondition evaluates
     *                                     to {@code false} against the
     *                                     loaded entity.
     */
    default void restoreById(final I id, final Predicate<VersionSnapshot> precondition) {

        final VersionSnapshot loaded = getOutputPortLoadVersionSnapshotForRestore().loadVersionSnapshot(id)
            .orElseThrow(() -> new NotFoundException(getModelClass(), id));

        if (!precondition.test(loaded)) {

            throw new PreconditionFailedException(
                "Precondition failed for " + getModelClass().getSimpleName() + " with id " + id);
        }
        getOutputPortRestoreById().restoreById(id);
    }
}
