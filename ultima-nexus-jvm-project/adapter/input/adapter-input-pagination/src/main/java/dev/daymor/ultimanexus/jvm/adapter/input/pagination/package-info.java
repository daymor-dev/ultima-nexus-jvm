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
 * Input adapter interfaces for paginated read-side request
 * handling.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.pagination.InputAdapterFindAll}
 * bridges an external interface (typically a REST controller) to
 * the
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.pagination.InputPortFindAll}
 * input port. The adapter translates the external representation
 * of a page request and ordering into the framework-agnostic
 * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest}
 * + {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Order}
 * contract, and translates the resulting page back to the wire
 * format.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.input.pagination;

import org.jspecify.annotations.NullMarked;
