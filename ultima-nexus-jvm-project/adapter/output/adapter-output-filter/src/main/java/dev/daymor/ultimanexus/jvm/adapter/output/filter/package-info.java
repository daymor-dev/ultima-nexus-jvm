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
 * Outbound adapters for filter-aware persistence operations —
 * both the read-side query and the predicate-driven bulk writes.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.filter.OutputAdapterFindAllFiltered}
 * implements the read-side
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered}
 * port and threads {@link dev.daymor.ultimanexus.jvm.adapter.Adaptable}
 * pipelines (with a package-private
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.filter.FilterPair}
 * carrier) that translate the filter, query, and result page
 * between the model and persistence representations. The
 * write-side trio
 * ({@link dev.daymor.ultimanexus.jvm.adapter.output.filter.OutputAdapterUpdateFiltered},
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.filter.OutputAdapterPatchFiltered},
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.filter.OutputAdapterDeleteFiltered})
 * implements the predicate-driven bulk-write output ports; since
 * a filtered write produces only an affected-row count, only the
 * inbound replacement template (for the update verb) needs
 * model-to-source translation and the result is re-typed
 * directly.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.output.filter;

import org.jspecify.annotations.NullMarked;
