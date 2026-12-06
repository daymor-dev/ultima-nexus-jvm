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
 * Vendor-neutral audit-history contracts.
 *
 * <p>
 * Defines the framework-agnostic surface an entity's audit trail is built
 * on:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord}
 * (one recorded revision — who changed what, and when),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy}
 * (whether a revision keeps the full state or only the changed fields),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery}
 * (the scope of a trail read — an entity, a tenant, optionally a single
 * revision),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.history.HistoryPort}
 * (the outbound seam a trail is read through, paginated), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.history.HistoryWriterPort}
 * (the append-only inbound seam a committed revision is recorded
 * through).
 * </p>
 *
 * <p>
 * No type here depends on Spring, an ORM, or a transport, so every
 * persistence backend implements the same contract as a peer — the reason
 * the framework records revisions itself rather than delegating to an
 * ORM-specific auditing module, which would confine the capability to
 * that one ORM.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.history;

import org.jspecify.annotations.NullMarked;
