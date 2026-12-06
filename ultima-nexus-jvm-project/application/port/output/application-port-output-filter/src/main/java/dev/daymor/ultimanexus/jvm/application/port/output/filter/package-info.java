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
 * Defines the application-layer output ports for filtered
 * find-many queries, filtered counting and aggregation, and the
 * three predicate-driven bulk writes.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered}
 * loads a filtered, paginated, ordered slice of entities;
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortCountFiltered}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortAggregateFiltered}
 * answer {@code COUNT} / aggregate queries scoped by the same
 * filter. The write-side trio —
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateFiltered},
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortPatchFiltered},
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortDeleteFiltered}
 * — applies a template update, a {@code Patch} document, or a
 * delete to every row matching the filter, returning a
 * {@code BulkResult} with the affected-row count. Infrastructure
 * adapters implement these by translating
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}
 * (+ {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery}
 * for the read side) into their native query language —
 * {@code SELECT}/{@code COUNT}/{@code CriteriaUpdate}/{@code CriteriaDelete}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.output.filter;

import org.jspecify.annotations.NullMarked;
