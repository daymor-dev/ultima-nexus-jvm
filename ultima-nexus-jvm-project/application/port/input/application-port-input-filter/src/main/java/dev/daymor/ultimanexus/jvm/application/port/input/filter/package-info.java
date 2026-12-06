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
 * Defines the application-layer input ports for filtered
 * find-many queries, filtered counting and aggregation, and the
 * three predicate-driven bulk writes.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortFindAllFiltered}
 * is the inbound contract adapters call when a request carries a
 * structured filter alongside the paging and ordering directives;
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortCountFiltered}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortAggregateFiltered}
 * answer the filtered {@code COUNT} / aggregate verbs. The
 * write-side trio —
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortUpdateFiltered},
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortPatchFiltered},
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortDeleteFiltered}
 * — applies a template update, a {@code Patch} document, or a
 * delete to every row matching the filter. Each port is a
 * default-method-only refinement of the corresponding capability
 * contract that delegates to its
 * {@code dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPort*Filtered}
 * peer; an implementing service need only supply the output port
 * to obtain the full filtered behaviour (and the unfiltered
 * "whole table" convenience verb for free, via
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest#empty()}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.input.filter;

import org.jspecify.annotations.NullMarked;
