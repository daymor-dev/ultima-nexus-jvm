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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Set;

/**
 * Erases every row of one {@code @OwnedBy} entity that belongs to a given owner.
 *
 * <p>
 * The generated stack contributes one per owned entity on a blocking store, so
 * {@link OwnedDataErasure} can erase an owner's data across the whole application
 * without anybody listing its tables. It runs in the caller's transaction: it
 * neither opens nor commits one, so a failure part-way rolls back with everything
 * the caller did around it.
 * </p>
 *
 * <p>
 * Rows that depend on the erased ones through a cascading relationship
 * ({@code cascade = REMOVE} or {@code orphanRemoval}) go with them, by the
 * store's own cascade. Rows of <em>another</em> owned entity that reference this
 * one are erased by that entity's eraser, which {@link #precedes()} orders first.
 * </p>
 *
 * {@snippet :
 *
 * long removed = eraser.erase("alice");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedDataErasure
 * @since  0.9.0
 */
public interface OwnedEntityEraser {

    /**
     * The simple name of the entity this eraser covers.
     *
     * @return the entity's simple name.
     */
    String entityName();

    /**
     * The owned entities whose rows may only be erased after this entity's, because
     * this entity's rows reference them.
     *
     * @return the simple names of the entities this one must be erased before.
     */
    default Set<String> precedes() {

        return Set.of();
    }

    /**
     * Erases the owner's rows of this entity, in the caller's transaction.
     *
     * @param  owner the owner value the rows carry, as the ownership resolver
     *               produces it.
     * @return       how many rows were erased, dependent rows not counted.
     */
    long erase(Object owner);
}
