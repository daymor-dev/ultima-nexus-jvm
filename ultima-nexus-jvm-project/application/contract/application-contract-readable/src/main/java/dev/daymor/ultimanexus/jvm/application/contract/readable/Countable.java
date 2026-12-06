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

package dev.daymor.ultimanexus.jvm.application.contract.readable;

import java.io.Serializable;

/**
 * Contract for counting the total number of entities.
 *
 * <p>
 * {@code Countable} is the irreducible aggregate-count capability
 * in the Ultima Nexus hexagonal architecture, peer to
 * {@link Readable}, {@link Existable} and {@link ListReadable}.
 * Input ports and application services implement this interface to
 * expose a row-count capability that does not materialise any
 * entity data — the persistence backend translates the call into
 * a single {@code SELECT COUNT(*)} query.
 * </p>
 *
 * <p>
 * Concrete count shapes — filtered, projected — live in
 * feature-contract modules and extend this interface so that opting
 * into a richer shape automatically answers the simpler one via an
 * inherited default implementation.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends Countable<UUID> {
 *
 *     @Override
 *     long count();
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface Countable<I extends Comparable<? super I> & Serializable> {

    /**
     * Counts the total number of rows in the underlying collection.
     *
     * @return The total row count; never negative.
     */
    long count();
}
