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
 * Provides the output ports for body-driven bulk write
 * operations.
 *
 * <p>
 * This package contains the outbound contracts the application
 * layer uses to persist a batch of entities in one round-trip:
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortSaveAll}
 * (batch insert),
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortUpdateAll}
 * (batch full-replacement of existing rows),
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortPatchAll}
 * (batch persist of entities the service has already patched),
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortDeleteAllById}
 * (batch delete by identifier). These are the batch primitives —
 * the per-item failure isolation, transaction strategy, and
 * outcome envelope live in the service layer, which calls these
 * ports once for an all-or-nothing batch and the single-row
 * write ports per item for the partial-success strategies.
 * Infrastructure adapters — typically Spring Data repositories —
 * implement these interfaces.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.output.bulk;

import org.jspecify.annotations.NullMarked;
