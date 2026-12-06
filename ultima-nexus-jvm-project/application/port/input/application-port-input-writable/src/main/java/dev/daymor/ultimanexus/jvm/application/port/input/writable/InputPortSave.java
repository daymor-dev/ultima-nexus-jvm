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

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.contract.writable.Creatable;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for saving a new entity.
 *
 * <p>
 * {@code InputPortSave} provides a default implementation of the
 * {@link Creatable} contract that validates the entity does not
 * already carry an identifier before delegating to an
 * {@link OutputPortSave}. If the entity's ID is non-null an
 * {@link InvalidInputException} is thrown, preventing accidental
 * updates through the save path.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements InputPortSave<UUID, Company> {
 *
 *     private final CompanyOutputPort outputPort;
 *
 *     @Override
 *     public OutputPortSave<Company> getOutputPortSave() {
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
 * @see        Creatable
 * @since      0.9.0
 */
public interface InputPortSave<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends Creatable<M, M> {

    /** Diagnostic prefix raised when a save is attempted on a model that already carries an identifier. */
    String ALREADY_HAS_ID_MESSAGE = "Can't save when already have an ID : ";

    /**
     * Gets the output port for saving an object.
     *
     * @return The output port.
     */
    OutputPortSave<M> getOutputPortSave();

    /**
     * Gets the model class.
     *
     * @return The model class.
     */
    Class<M> getModelClass();

    /**
     * Returns whether the store assigns the identifier of a new model.
     *
     * <p>
     * When it does — the default — a create that already carries an
     * identifier is refused, since it can only be an update sent down the
     * wrong path. An entity whose key is business data the client supplies
     * (a composite or natural key) returns {@code false}, and its create then
     * carries the identifier through every entry point alike.
     * </p>
     *
     * {@snippet :
     *
     * @Override
     * public boolean storeAssignsId() {
     *
     *     return false;
     * }
     * }
     *
     * @return {@code true} when the store assigns the identifier;
     *         {@code false} when the client supplies it.
     */
    default boolean storeAssignsId() {

        return true;
    }

    /**
     * Save an {@link Identifiable}.
     *
     * <p>
     * Delegates to {@link #saveVersioned(Identifiable)} and discards the
     * freshness snapshot, so both entry points share one implementation. A caller
     * that decorates the save — publishing a domain event, calling out to another
     * system, evicting a cache — therefore only has to override the versioned
     * method to cover an entity whose controller asks for a snapshot as well as
     * one whose controller does not.
     * </p>
     *
     * @param  model                 The {@link Identifiable} to save.
     * @return                       The saved {@link Identifiable}.
     * @throws InvalidInputException If the {@link Identifiable} already has an
     *                               ID.
     */
    @Override
    default M save(final M model) {

        return saveVersioned(model).body();
    }

    /**
     * Saves a new {@link Identifiable} and returns it paired with the
     * freshness coordinates captured in the same transaction, so a
     * controller can set proactive {@code ETag} / {@code Last-Modified}
     * response headers from a body that omits those persistence-side
     * columns. Performs the same no-existing-ID guard as
     * {@link #save(Identifiable)} before delegating to
     * {@link OutputPortSave#saveVersioned(Identifiable)}.
     *
     * @param  model                 The {@link Identifiable} to save.
     * @return                       The saved model paired with its
     *                               freshness snapshot.
     * @throws InvalidInputException If the {@link Identifiable} already
     *                               has an ID.
     */
    default VersionedResult<M> saveVersioned(final M model) {

        if (storeAssignsId() && model.getId() != null) {

            throw new InvalidInputException(ALREADY_HAS_ID_MESSAGE + getModelClass().getSimpleName());
        }

        return getOutputPortSave().saveVersioned(model);
    }
}
