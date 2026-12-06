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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Transaction strategy for body-driven bulk operations.
 *
 * <p>
 * Selects the trade-off between strict atomicity and tolerance
 * for partial success when an item in a bulk request fails.
 * Predicate-driven bulk operations (which compile to a single
 * SQL statement) ignore this knob — atomicity is intrinsic to
 * the {@code UPDATE ... WHERE} / {@code DELETE ... WHERE} they
 * compile to. The strategy is configured per entity via the
 * {@code @Bulk(defaultStrategy = ...)} annotation and may be
 * overridden per request via {@code BulkRequest.strategyOverride()}.
 * </p>
 *
 * {@snippet :
 * // Default — partial success: failed items reported, successful items committed
 * @Bulk(operations = BulkOperation.SAVE_ALL)
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // All-or-nothing — any item failure rolls back the whole request
 * @Bulk(operations = BulkOperation.SAVE_ALL, defaultStrategy = BulkStrategy.ALL_OR_NOTHING)
 * public record Payment(@Nullable UUID id, BigDecimal amount) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkOperation
 * @since  0.9.0
 */
public enum BulkStrategy {

    /**
     * Single transaction wrapping the whole bulk request.
     *
     * <p>
     * Any item failure rolls back every preceding item. The
     * response reports {@code successCount = 0} and lists every
     * item as {@code SKIPPED} except the failing one. This is the
     * correct strategy for financial / accounting flows where
     * partial commits would leave the system in an inconsistent
     * state.
     * </p>
     */
    ALL_OR_NOTHING,

    /**
     * Independent transactions per item.
     *
     * <p>
     * Each item runs in its own
     * {@code Propagation.REQUIRES_NEW} transaction. Failures are
     * isolated — successful items commit even if siblings fail.
     * The response reports each outcome individually. This is the
     * framework default and the right choice for idempotent or
     * independent items (CSV imports, notification sends, log row
     * inserts).
     * </p>
     */
    PARTIAL,

    /**
     * Single outer transaction with per-item savepoints.
     *
     * <p>
     * Wraps the request in one outer transaction and creates a
     * savepoint before each item. On failure, rolls back to the
     * savepoint and continues. Final commit promotes every
     * successful item; final rollback (e.g., on system error)
     * discards everything. Combines the consistency of a single
     * transaction (one connection, one log entry, one isolation
     * boundary) with the per-item failure isolation of
     * {@link #PARTIAL}. Slightly slower per-item than
     * {@link #PARTIAL} due to savepoint overhead.
     * </p>
     */
    BEST_EFFORT
}
