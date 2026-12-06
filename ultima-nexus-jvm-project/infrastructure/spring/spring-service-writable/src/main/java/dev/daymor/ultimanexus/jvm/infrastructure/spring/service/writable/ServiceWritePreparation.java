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

import java.util.Set;

import dev.daymor.ultimanexus.jvm.application.contract.writable.WritableFields;

/**
 * Sets the values the server owns on a model before a create or a full
 * replacement reaches its output port.
 *
 * <p>
 * Mixed into every blocking create and replace service. The defaults hand the
 * model back unchanged; a generated service overrides them for an entity with
 * server-managed state — a {@code @StateMachine} entity starts every new row in
 * its initial state, and keeps the stored state on a replacement, so the state
 * changes only through its transitions whatever the request body carried. The
 * hooks run inside the write's transaction, before its write guards, so a guard
 * sees the row exactly as it is about to be stored.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Order prepareCreate(final Order model) {
 *
 *     return model.toBuilder().status(OrderStatus.DRAFT).build();
 * }
 *
 * @Override
 * public Order prepareUpdate(final UUID id, final Order model) {
 *
 *     return getOutputPortFindById().findById(id)
 *         .map(stored -> model.toBuilder().status(stored.getStatus()).build())
 *         .orElse(model);
 * }
 * }
 *
 * @param  <I> the identifier type of the written entity.
 * @param  <M> the model type the service writes.
 * @author     Malcolm Rozé
 * @see        ServiceWriteGuarded
 * @since      0.9.0
 */
public interface ServiceWritePreparation<I, M> {

    /**
     * Returns the model a create stores.
     *
     * @param  model the model the caller asked to create.
     * @return       the model with its server-managed values set; the
     *               argument itself by default.
     */
    default M prepareCreate(final M model) {

        return model;
    }

    /**
     * Returns the model a full replacement stores.
     *
     * @param  id    the identifier of the replaced row.
     * @param  model the replacement the caller sent.
     * @return       the replacement with its server-managed values carried
     *               over from the stored row; the argument itself by default.
     */
    default M prepareUpdate(final I id, final M model) {

        return model;
    }

    /**
     * Returns the properties only the server writes.
     *
     * <p>
     * A write that names fields — {@code updateFieldsByIdIf} — never reaches
     * {@link #prepareUpdate}, which carries server-managed values over a whole
     * replacement. What it must do instead is refuse to write those values
     * itself, so a {@code @StateMachine} entity names its state property here
     * and the state still moves only through its transitions.
     * </p>
     *
     * @return the property names a write by field name must refuse; none by
     *         default.
     */
    default Set<String> serverOwnedFields() {

        return Set.of();
    }

    /**
     * Refuses a field selection no store could honour: an empty one, or one
     * naming a property only the server writes.
     *
     * @param fields the property names a write asked to change.
     */
    default void requireWritableFields(final Set<String> fields) {

        WritableFields.require(fields, serverOwnedFields());
    }
}
