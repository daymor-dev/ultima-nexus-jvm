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

/**
 * Defines the pagination and sorting contracts for the application
 * layer.
 *
 * <p>
 * This package contains framework-agnostic types for describing a
 * paginated query request and its response. It has no runtime
 * dependency on any persistence or web framework — a persistence
 * adapter translates its native pagination types to and from
 * these contracts at the infrastructure boundary.
 * </p>
 *
 * <p>
 * Primary types:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest}
 * — request for a page of results, supporting offset and
 * cursor pagination modes.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Page}
 * — the page returned in response to a request.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.pagination.CursoredPage}
 * — a page whose boundaries are identified by cursor values,
 * with one cursor per result.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort}
 * — a single ordering directive.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Order}
 * — an ordered list of {@code Sort} directives by
 * precedence.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Direction}
 * — the sort direction, ascending or descending.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Pageable}
 * — the read-side capability contract: an entity supports a
 * paginated find-many query.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import org.jspecify.annotations.NullMarked;
