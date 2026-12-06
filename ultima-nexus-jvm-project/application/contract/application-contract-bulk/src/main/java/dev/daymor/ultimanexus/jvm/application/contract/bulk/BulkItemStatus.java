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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

/**
 * The per-item disposition of a body-driven bulk operation.
 *
 * <p>
 * Each {@link BulkItemOutcome} in a {@link BulkResult} carries
 * exactly one of these statuses. The four success values
 * distinguish what the server actually did to the row — a
 * create, an update, a delete, or a deliberate no-op skip (for
 * example an idempotent retry whose effect was already applied) —
 * while {@link #FAILED} marks an item the server could not
 * process, in which case {@link BulkItemOutcome#error()} carries
 * the reason.
 * </p>
 *
 * {@snippet :
 *
 * BulkItemOutcome<Company> created = new BulkItemOutcome<>(0, null, BulkItemStatus.CREATED, company, null);
 *
 * boolean ok = created.status() != BulkItemStatus.FAILED; // true
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkItemOutcome
 * @see    BulkResult
 * @since  0.9.0
 */
public enum BulkItemStatus {

    /** The item resulted in a new row being created. */
    CREATED,

    /** The item resulted in an existing row being updated. */
    UPDATED,

    /** The item resulted in an existing row being deleted. */
    DELETED,

    /**
     * The item was accepted but produced no state change — for
     * example an idempotent retry whose effect was already
     * applied, or a delete of a row that no longer exists.
     */
    SKIPPED,

    /**
     * The item could not be processed;
     * {@link BulkItemOutcome#error()} carries the reason.
     */
    FAILED;

    /**
     * Returns whether this status denotes a successfully-processed
     * item (anything other than {@link #FAILED}).
     *
     * @return {@code true} unless this is {@link #FAILED}.
     */
    public boolean isSuccess() {

        return this != FAILED;
    }
}
