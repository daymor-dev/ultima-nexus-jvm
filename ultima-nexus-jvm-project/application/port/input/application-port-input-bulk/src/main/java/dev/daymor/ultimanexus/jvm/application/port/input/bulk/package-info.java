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
 * Provides the input ports for body-driven bulk write use cases.
 *
 * <p>
 * This package contains the inbound contracts a web adapter calls
 * to run a bulk operation: each takes a parsed
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest}
 * (or, for the delete verb, a list of identifiers) plus the
 * resolved
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits}
 * and returns a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * envelope. The three-phase orchestration each one performs —
 * safety pre-check against the limits, transaction-strategy
 * boundary, per-item or batched delegation to the output ports —
 * lives in the infrastructure service layer; these interfaces
 * just name the use case the way
 * {@code dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById}
 * names the single-row patch use case.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.input.bulk;

import org.jspecify.annotations.NullMarked;
