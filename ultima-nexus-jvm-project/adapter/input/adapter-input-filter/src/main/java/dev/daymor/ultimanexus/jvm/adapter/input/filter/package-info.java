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
 * Inbound adapters for filter-aware request handling — both the
 * read-side query and the predicate-driven bulk writes.
 *
 * <p>
 * Every adapter binds a per-entity typed
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest}
 * record as the inbound shape; the record folds itself into a
 * framework-agnostic
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}
 * via {@code toFilterRequest()}. The read-side adapter
 * ({@link dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterFindAllFiltered},
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterCountFiltered},
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterAggregateFiltered})
 * bridges to the read-side filter input ports; the write-side
 * trio
 * ({@link dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterUpdateFiltered},
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterPatchFiltered},
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterDeleteFiltered})
 * bridges to the predicate-driven bulk-write input ports, mapping
 * any inbound body to the domain model and the resulting
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * to the outbound response. Each write adapter answers the
 * unfiltered {@code .../bulk} verb by routing through
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest#empty()}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.input.filter;

import org.jspecify.annotations.NullMarked;
