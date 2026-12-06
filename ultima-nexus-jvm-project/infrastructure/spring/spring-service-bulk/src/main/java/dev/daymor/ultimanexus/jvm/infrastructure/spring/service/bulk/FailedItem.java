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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import org.jspecify.annotations.Nullable;

/**
 * Mutable single-slot holder recording which item failed inside an
 * all-or-nothing transaction callback, so the failing index and
 * exception are visible after the callback (and the transaction
 * rollback) have completed.
 */
final class FailedItem {

    /** Index of the failed item, or {@code -1} when none failed. */
    private int index = -1;

    /** The exception the failed item raised, or {@code null} when none failed. */
    private @Nullable Throwable cause;

    /**
     * Records the failing item's index and exception.
     *
     * @param failedIndex the zero-based index of the failed item.
     * @param failedCause the exception that item raised.
     */
    void record(final int failedIndex, final Throwable failedCause) {

        this.index = failedIndex;
        this.cause = failedCause;
    }

    /**
     * Returns whether an item has been recorded as failed.
     *
     * @return {@code true} once {@link #record(int, Throwable)} has
     *         been called.
     */
    boolean isPresent() {

        return index >= 0;
    }

    /**
     * Returns the recorded failing index.
     *
     * @return the index, or {@code -1} when none recorded.
     */
    int failedIndex() {

        return index;
    }

    /**
     * Returns the recorded failure cause.
     *
     * @return the exception the failed item raised; never
     *         {@code null} once {@link #isPresent()} is
     *         {@code true}.
     */
    Throwable failedCause() {

        final Throwable recorded = cause;

        if (recorded == null) {

            throw new IllegalStateException("no failure recorded");
        }
        return recorded;
    }
}
