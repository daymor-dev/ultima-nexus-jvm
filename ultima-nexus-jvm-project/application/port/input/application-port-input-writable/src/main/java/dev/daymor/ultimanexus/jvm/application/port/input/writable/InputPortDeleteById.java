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
import dev.daymor.ultimanexus.jvm.application.contract.writable.Deletable;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortLoadVersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for deleting an entity by its identifier.
 *
 * <p>
 * {@code InputPortDeleteById} provides a default implementation of
 * the {@link Deletable} contract that first verifies the entity
 * exists via {@link OutputPortExistsById} and throws a
 * {@link NotFoundException} if it does not. Only when the entity
 * is confirmed to exist is the deletion delegated to
 * {@link OutputPortDeleteById}.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements InputPortDeleteById<UUID, Company> {
 *
 *     private final CompanyOutputPort outputPort;
 *
 *     @Override
 *     public OutputPortDeleteById<UUID> getOutputPortDeleteById() {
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
 *     public Class<Company> getModelClass() {
 *
 *         return Company.class;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        Deletable
 * @since      0.9.0
 */
public interface InputPortDeleteById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends Deletable<I> {

    /**
     * Gets the output port for deleting an object by its ID.
     *
     * @return The output port.
     */
    OutputPortDeleteById<I> getOutputPortDeleteById();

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
     * precondition is in play (RFC 7232 conditional deletes). Returns
     * {@code null} by default — implementations that want to support
     * {@link #deleteById(Comparable, Predicate)} with a non-trivial
     * predicate must override this getter.
     *
     * @return The version-snapshot output port, or {@code null} when
     *         conditional deletes are not supported.
     */
    @Nullable
    default OutputPortLoadVersionSnapshot<I> getOutputPortLoadVersionSnapshotForDelete() {

        return null;
    }

    /**
     * Delete an {@link Identifiable} with the specified ID.
     *
     * <p>
     * Convenience overload equivalent to calling
     * {@link #deleteById(Comparable, Predicate)} with an
     * always-{@code true} precondition.
     * </p>
     *
     * @param  id                The ID of the {@link Identifiable} to
     *                           delete.
     * @throws NotFoundException If no {@link Identifiable} with the
     *                           specified ID exists in the data storage.
     */
    @Override
    default void deleteById(final I id) {

        deleteById(id, ignored -> true);
    }

    /**
     * Delete an {@link Identifiable} with the specified ID, evaluating
     * a precondition against the persisted target before the delete.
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
     * {@link #getOutputPortLoadVersionSnapshotForDelete()} must return a non-{@code null}
     * port. The default short-circuits the load when the predicate is
     * the always-{@code true} sentinel produced by
     * {@link #deleteById(Comparable)} — preserving the
     * single-{@code existsById}-query path for unconditional deletes.
     * </p>
     *
     * @param  id                          The ID of the
     *                                     {@link Identifiable} to delete.
     * @param  precondition                The post-load guard;
     *                                     {@code true} means proceed,
     *                                     {@code false} means abort with
     *                                     HTTP 412.
     * @throws NotFoundException           If no {@link Identifiable} with
     *                                     the specified ID exists.
     * @throws PreconditionFailedException When the precondition evaluates
     *                                     to {@code false} against the
     *                                     loaded entity.
     */
    default void deleteById(final I id, final Predicate<VersionSnapshot> precondition) {

        evaluatePrecondition(id, precondition);
        getOutputPortDeleteById().deleteById(id);
    }

    private void evaluatePrecondition(final I id, final Predicate<VersionSnapshot> precondition) {

        final OutputPortLoadVersionSnapshot<I> snapshotPort = getOutputPortLoadVersionSnapshotForDelete();

        if (snapshotPort == null) {

            if (!getOutputPortExistsById().existsById(id)) {

                throw new NotFoundException(getModelClass(), id);
            }

            return;
        }

        final VersionSnapshot loaded
            = snapshotPort.loadVersionSnapshot(id).orElseThrow(() -> new NotFoundException(getModelClass(), id));

        if (!precondition.test(loaded)) {

            throw new PreconditionFailedException(
                "Precondition failed for " + getModelClass().getSimpleName() + " with id " + id);
        }
    }
}
