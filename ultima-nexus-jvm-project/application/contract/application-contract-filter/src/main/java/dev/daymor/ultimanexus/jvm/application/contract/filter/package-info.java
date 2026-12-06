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
 * Defines the filter contracts for the application layer.
 *
 * <p>
 * This package contains framework-agnostic types for describing
 * a structured filter request. It has no runtime dependency on
 * any persistence or web framework — a persistence adapter
 * translates these contracts into native query predicates at
 * the infrastructure boundary.
 * </p>
 *
 * <p>
 * Primary types:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}
 * — an ordered list of filter criteria combined by logical
 * conjunction.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion}
 * — a single field/operator/values triple.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.annotation.Operator}
 * — the supported comparison operators.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest}
 * — marker contract for per-entity typed filter records that
 * fold themselves into a {@code FilterRequest} via
 * {@code toFilterRequest()}.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.Filterable}
 * — the read-side capability contract: an entity supports
 * a structured-filter find-many query.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.CountableFiltered},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.AggregatableFiltered}
 * — filter-aware count and aggregation capability contracts.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.filter;

import org.jspecify.annotations.NullMarked;
