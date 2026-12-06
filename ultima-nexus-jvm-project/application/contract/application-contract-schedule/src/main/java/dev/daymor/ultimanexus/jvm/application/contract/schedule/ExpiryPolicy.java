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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.time.Duration;
import java.util.Objects;

/**
 * How long a row is kept past its expiry and how much one purge run may delete.
 *
 * <p>
 * A purge is bounded by construction: each run deletes at most {@code batchSize * maxBatches} rows, in batches of
 * {@code batchSize}, so a table that has grown far behind the retention is worked off over several runs instead of
 * in one statement that locks the table and floods the log. The limits are capped, so a misconfigured value cannot
 * turn the purge into an unbounded delete.
 * </p>
 *
 * {@snippet :
 *
 * ExpiryPolicy policy = new ExpiryPolicy(Duration.ofDays(30), 1_000, 100);
 * }
 *
 * <p>
 * The limits apply to each rule of a purge separately: the rule for expired rows, the rule for rows spent before
 * they expired and the rule for parents without children each delete at most {@code batchSize * maxBatches} rows per
 * run.
 * </p>
 *
 * @param  retention      how long past its expiry a row is kept; zero deletes a row once its expiry has passed. For
 *                        a parent without children, how old the parent must be before it can be taken
 * @param  batchSize      the most rows one delete statement removes
 * @param  maxBatches     the most delete statements one run issues
 * @param  spentRetention how long a row marked spent by a moment (a consumption time) is kept past it; zero deletes
 *                        it at once. A row marked spent by a flag is deleted at once
 * @author                Malcolm Rozé
 * @see                   ExpiryPolicies
 * @since                 0.9.0
 */
public record ExpiryPolicy(Duration retention, int batchSize, int maxBatches, Duration spentRetention) {

    /** The largest batch a run may delete in one statement. */
    public static final int MAX_BATCH_SIZE = 10_000;

    /** The most batches a run may issue. */
    public static final int MAX_BATCHES = 10_000;

    /**
     * Canonical constructor enforcing the bounds.
     *
     * @param  retention                how long past its expiry a row is kept
     * @param  batchSize                the most rows one delete statement removes
     * @param  maxBatches               the most delete statements one run issues
     * @param  spentRetention           how long past its spent moment a row is kept
     * @throws IllegalArgumentException when the retention is negative or a limit is outside its bounds
     */
    public ExpiryPolicy {

        Objects.requireNonNull(retention, "retention");
        Objects.requireNonNull(spentRetention, "spentRetention");

        if (retention.isNegative()) {

            throw new IllegalArgumentException("The retention of an expiry policy must not be negative.");
        }

        if (spentRetention.isNegative()) {

            throw new IllegalArgumentException("The spent retention of an expiry policy must not be negative.");
        }

        requireWithin("batch size", batchSize, MAX_BATCH_SIZE);
        requireWithin("batch count", maxBatches, MAX_BATCHES);
    }

    /**
     * Creates a policy that deletes rows marked spent at once.
     *
     * @param retention  how long past its expiry a row is kept
     * @param batchSize  the most rows one delete statement removes
     * @param maxBatches the most delete statements one run issues
     */
    public ExpiryPolicy(final Duration retention, final int batchSize, final int maxBatches) {

        this(retention, batchSize, maxBatches, Duration.ZERO);
    }

    private static void requireWithin(final String what, final int value, final int max) {

        if (value < 1 || value > max) {

            throw new IllegalArgumentException(
                "The " + what + " of an expiry policy must be between 1 and " + max + ", but was " + value + '.');
        }
    }

    /**
     * Returns the most rows one run deletes.
     *
     * @return the batch size times the batch count.
     */
    public long runLimit() {

        return (long) batchSize * maxBatches;
    }
}
