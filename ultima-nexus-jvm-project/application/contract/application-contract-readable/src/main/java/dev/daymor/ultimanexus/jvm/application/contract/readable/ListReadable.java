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
import java.util.List;

/**
 * Contract for retrieving a bounded list of entities without
 * supplying explicit paging or filtering arguments.
 *
 * <p>
 * {@code ListReadable} is the irreducible read-many capability
 * in the Ultima Nexus hexagonal architecture. It deliberately
 * does <em>not</em> expose an unbounded {@code findAll()} that
 * returns every row in the underlying table; doing so is the
 * canonical 2018-era footgun that dies on production datasets.
 * Instead, {@link #findAll()} returns the first slice of the
 * collection, capped at {@link #DEFAULT_PAGE_CAP} rows. Callers
 * who knowingly want more rows must use a richer capability
 * (e.g. {@link Object} a paginated overload with an explicit
 * page size) — the framework refuses to silently materialise a
 * billion rows.
 * </p>
 *
 * <p>
 * Concrete read-many shapes — paginated, filtered, projected,
 * counted — live in feature-contract modules and extend this
 * interface so that opting into a richer shape never invalidates
 * the simpler one. A service that implements
 * {@link dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable}
 * (via a paginated capability, a filtered capability, …)
 * automatically answers {@link #findAll()} via the inherited
 * default implementation supplied by the chosen capability.
 * </p>
 *
 * <p>
 * The {@link #DEFAULT_PAGE_CAP} value applies only to the no-arg
 * {@link #findAll()} convenience overload. HTTP requests that
 * arrive without an explicit {@code ?size=} are still subject
 * to the runtime {@code pagination.default-size} property,
 * which is read by the Spring MVC argument resolver and may
 * differ from {@link #DEFAULT_PAGE_CAP}.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends ListReadable<UUID, Company> {
 *     // Inherited via the paginated capability:
 *     // returns up to ListReadable.DEFAULT_PAGE_CAP rows.
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <OUT> The element output type.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface ListReadable<I extends Comparable<? super I> & Serializable, OUT> {

    /**
     * The maximum number of rows the no-arg {@link #findAll()}
     * may return. Programmatic callers wanting more rows must
     * use a richer capability with an explicit page size.
     */
    int DEFAULT_PAGE_CAP = 20;

    /**
     * Retrieves the first slice of the collection, capped at
     * {@link #DEFAULT_PAGE_CAP} rows.
     *
     * <p>
     * Concrete capability subinterfaces (e.g. a paginated
     * capability, a filtered capability) override this with a
     * default implementation that delegates to their richer
     * overload using {@link #DEFAULT_PAGE_CAP}, so a service
     * implementing one of those subinterfaces does not need to
     * provide an explicit body for this method.
     * </p>
     *
     * @return a bounded list of results; never {@code null};
     *         may be empty when the underlying collection has
     *         no rows.
     */
    List<OUT> findAll();
}
