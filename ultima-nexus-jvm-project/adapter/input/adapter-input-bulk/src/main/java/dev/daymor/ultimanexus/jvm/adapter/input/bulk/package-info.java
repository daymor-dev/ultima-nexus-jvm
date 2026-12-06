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
 * Inbound adapters for the body-driven bulk write operations
 * exposed on the {@code .../bulk} sub-path.
 *
 * <p>
 * Each adapter
 * ({@link dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterSaveAll},
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterUpdateAll},
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterPatchAll},
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterDeleteAllById})
 * bridges an external interface (typically a Spring MVC
 * controller) to its
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.bulk}
 * counterpart. The adapter translates the wire payload of the
 * envelope request — folding each inbound item through the same
 * per-item
 * {@link dev.daymor.ultimanexus.jvm.adapter.Adaptable} chain the
 * single-item write adapters use — calls the input port with the
 * resolved
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits},
 * and converts the resulting
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * into the outbound envelope through a result-to-response
 * pipeline.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.input.bulk;

import org.jspecify.annotations.NullMarked;
