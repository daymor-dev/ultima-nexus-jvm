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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ReplaceIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.writable.Updatable;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortLoadVersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for fully updating an entity by its
 * identifier.
 *
 * <p>
 * {@code InputPortUpdateById} provides a default implementation of
 * the {@link Updatable} contract with built-in validation. The
 * addressed ID is authoritative ({@link ReplaceIdentity}): the model
 * may omit its own ID, and a model that carries an ID must carry the
 * addressed one. The entity is looked up first, under the caller's scope:
 * a row the caller cannot reach answers as missing whatever the model
 * carries. The entity must exist before the update is delegated
 * to {@link OutputPortUpdateById}, which writes the row the addressed
 * ID names. Validation failures result in {@link InvalidInputException};
 * missing entities result in {@link NotFoundException}.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class MyService implements InputPortUpdateById<UUID, Item> {
 *
 *     private final MyOutputPort outputPort;
 *
 *     @Override
 *     public OutputPortUpdateById<UUID, Item> getOutputPortUpdateById() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public OutputPortExistsById<UUID> getOutputPortExistsById() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public Class<Item> getModelClass() {
 *
 *         return Item.class;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        Updatable
 * @since      0.9.0
 */
public interface InputPortUpdateById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends Updatable<I, M, M> {

    /**
     * Gets the output port for updating an object by its ID.
     *
     * @return The output port.
     */
    OutputPortUpdateById<I, M> getOutputPortUpdateById();

    /**
     * Gets the output port for verifying if an object exists by its ID.
     *
     * @return The output port.
     */
    OutputPortExistsById<I> getOutputPortExistsById();

    /**
     * Gets the model class.
     *
     * @return The model class.
     */
    Class<M> getModelClass();

    /**
     * Returns the output port used to load the persisted resource's
     * freshness coordinates ({@code @Version} / last-modified) when a
     * precondition is in play (RFC 7232 conditional updates). Returns
     * {@code null} by default — implementations that want to support
     * {@link #updateById(Comparable, Identifiable, Predicate)} with a
     * non-trivial predicate must override this getter.
     *
     * @return The version-snapshot output port, or {@code null} when
     *         conditional updates are not supported.
     */
    @Nullable
    default OutputPortLoadVersionSnapshot<I> getOutputPortLoadVersionSnapshotForUpdate() {

        return null;
    }

    /**
     * Update an {@link Identifiable} with the specified ID.
     *
     * <p>
     * Convenience overload equivalent to calling
     * {@link #updateById(Comparable, Identifiable, Predicate)} with
     * an always-{@code true} precondition.
     * </p>
     *
     * @param  id                    The id of the {@link Identifiable} to
     *                               update.
     * @param  model                 The {@link Identifiable} to update.
     * @return                       The updated {@link Identifiable}.
     * @throws NotFoundException     If no {@link Identifiable} with the
     *                               specified ID exists in the data storage.
     * @throws InvalidInputException If the {@link Identifiable} carries an
     *                               ID other than the specified one.
     */
    @Override
    default M updateById(final I id, final M model) {

        return updateById(id, model, ignored -> true);
    }

    /**
     * Update an {@link Identifiable} with the specified ID, evaluating
     * a precondition against the persisted target before the update.
     *
     * <p>
     * The predicate is the integration seam for RFC 7232 conditional
     * requests: the controller layer parses {@code If-Match} /
     * {@code If-Unmodified-Since} headers into a {@code Predicate<M>}
     * that compares the inbound bound to the loaded entity's
     * {@code @Version} or last-modified timestamp. When the predicate
     * returns {@code false}, this method raises
     * {@link PreconditionFailedException} so the controller layer can
     * map it to HTTP 412.
     * </p>
     *
     * <p>
     * When the supplied predicate is non-trivial,
     * {@link #getOutputPortLoadVersionSnapshotForUpdate()} must return a non-{@code null}
     * port; otherwise an {@link UnsupportedOperationException} is
     * raised. The default short-circuits the load when the predicate
     * is the always-{@code true} sentinel produced by
     * {@link #updateById(Comparable, Identifiable)} — preserving the
     * single-query path for unconditional writes.
     * </p>
     *
     * <p>
     * Delegates to
     * {@link #updateByIdVersioned(Comparable, Identifiable, Predicate)} and discards
     * the freshness snapshot, so both entry points share one implementation. A caller
     * that decorates the update — publishing a domain event, calling out to another
     * system, evicting a cache — therefore only has to override the versioned method
     * to cover an entity whose controller asks for a snapshot as well as one whose
     * controller does not.
     * </p>
     *
     * @param  id                          The id of the
     *                                     {@link Identifiable} to update.
     * @param  model                       The {@link Identifiable} to
     *                                     update.
     * @param  precondition                The post-load guard;
     *                                     {@code true} means proceed,
     *                                     {@code false} means abort with
     *                                     HTTP 412.
     * @return                             The updated {@link Identifiable}.
     * @throws NotFoundException           If no {@link Identifiable} with
     *                                     the specified ID exists.
     * @throws InvalidInputException       If the {@link Identifiable}
     *                                     carries an ID other than the
     *                                     specified one.
     * @throws PreconditionFailedException When the precondition evaluates
     *                                     to {@code false} against the
     *                                     loaded entity.
     */
    default M updateById(final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        return updateByIdVersioned(id, model, precondition).body();
    }

    /**
     * Updates an {@link Identifiable} and returns it paired with the
     * freshness coordinates captured in the same transaction, so a
     * controller can set proactive {@code ETag} / {@code Last-Modified}
     * response headers from a body that omits those persistence-side
     * columns. Runs the same identity validation and precondition
     * evaluation as
     * {@link #updateById(Comparable, Identifiable, Predicate)} before
     * delegating to
     * {@link OutputPortUpdateById#updateByIdVersioned(Comparable, Identifiable)}.
     *
     * @param  id                          The id of the
     *                                     {@link Identifiable} to update.
     * @param  model                       The {@link Identifiable} to
     *                                     update.
     * @param  precondition                The post-load guard.
     * @return                             The updated model paired with
     *                                     its freshness snapshot.
     * @throws NotFoundException           If no {@link Identifiable} with
     *                                     the specified ID exists.
     * @throws InvalidInputException       If the {@link Identifiable}
     *                                     carries an ID other than the
     *                                     specified one.
     * @throws PreconditionFailedException When the precondition evaluates
     *                                     to {@code false}.
     */
    default VersionedResult<M> updateByIdVersioned(
        final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        validateForUpdate(id, model, precondition);

        return getOutputPortUpdateById().updateByIdVersioned(id, model);
    }

    private void validateForUpdate(final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        final @Nullable VersionSnapshot loaded = loadForUpdate(id);

        ReplaceIdentity.require(id, model.getId(), getModelClass().getSimpleName());

        if (loaded != null && !precondition.test(loaded)) {

            throw new PreconditionFailedException(
                "Precondition failed for " + getModelClass().getSimpleName() + " with id " + id);
        }
    }

    // The row the caller may reach is looked up before anything else is said about the request, so a row of
    // another tenant or subject answers as a missing one whatever the body carries, never as a refused identity.
    private @Nullable VersionSnapshot loadForUpdate(final I id) {

        final OutputPortLoadVersionSnapshot<I> snapshotPort = getOutputPortLoadVersionSnapshotForUpdate();

        if (snapshotPort == null) {

            if (!getOutputPortExistsById().existsById(id)) {

                throw new NotFoundException(getModelClass(), id);
            }

            return null;
        }
        return snapshotPort.loadVersionSnapshot(id).orElseThrow(() -> new NotFoundException(getModelClass(), id));
    }
}
