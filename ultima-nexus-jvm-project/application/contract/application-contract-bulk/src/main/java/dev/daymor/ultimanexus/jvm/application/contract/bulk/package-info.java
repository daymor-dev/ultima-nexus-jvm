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
 * Defines the bulk and filtered-write contracts for the
 * application layer.
 *
 * <p>
 * This package contains framework-agnostic types describing a
 * bulk write request and its outcome envelope. It has no runtime
 * dependency on any persistence or web framework — a web-layer
 * adapter parses the incoming HTTP body into a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest},
 * an application service iterates it, and the resulting
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * is serialized back to the response. Per-item failures travel as
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemError}
 * value records that the web layer maps to RFC 7807
 * {@code application/problem+json} at the boundary.
 * </p>
 *
 * <p>
 * Primary types:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest}
 * — the parsed body-driven bulk request (items, optional per-item
 * client identifiers, optional transaction-strategy and
 * validation-handling overrides).</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * — the response envelope: per-item outcomes plus summary counts
 * and an optional echoed idempotency key.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome}
 * — one entry in the outcomes list: index, optional client
 * identifier, status, and either the resulting item or the
 * error.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus}
 * — the per-item disposition ({@code CREATED}, {@code UPDATED},
 * {@code DELETED}, {@code SKIPPED}, {@code FAILED}).</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemError}
 * — a framework-agnostic RFC-7807-shaped error carried by a
 * failed item outcome.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits}
 * — the resolved per-request safety caps (item count,
 * affected-row count, the per-operation filter-required policy,
 * the idempotency-required policy).</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkUpdatableFiltered},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkPatchableFiltered},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkDeletableFiltered}
 * — the three predicate-driven write-side capabilities: mass
 * {@code UPDATE … WHERE}, filter-aware {@code PATCH}, and mass
 * {@code DELETE … WHERE}, each scoped by the same typed filter the
 * read endpoints use. A service implements only the ones whose
 * endpoints it exposes (peers of {@code CountableFiltered} /
 * {@code AggregatableFiltered} on the read side).</li>
 * </ul>
 *
 * <p>
 * The {@code @Bulk} annotation and its
 * {@link dev.daymor.ultimanexus.jvm.annotation.BulkOperation} /
 * {@link dev.daymor.ultimanexus.jvm.annotation.BulkStrategy} /
 * {@link dev.daymor.ultimanexus.jvm.annotation.BulkSafety}
 * vocabulary enums live in the annotation module; the runtime
 * types here ({@code BulkLimits}, {@code BulkRequest}) reference
 * them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import org.jspecify.annotations.NullMarked;
