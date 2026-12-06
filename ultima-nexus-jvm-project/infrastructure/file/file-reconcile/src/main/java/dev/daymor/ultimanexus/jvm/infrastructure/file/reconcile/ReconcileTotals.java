/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.util.ArrayList;
import java.util.List;

/**
 * The mutable counters of one reconciliation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReconcileTotals {

    /** The buckets refused. */
    private final List<String> refusedBuckets = new ArrayList<>();

    /** Stored files a row refers to. */
    private long referencedCount;

    /** Unreferenced files left alone for their age. */
    private long youngCount;

    /** Orphans found. */
    private long foundCount;

    /** The bytes the orphans occupy. */
    private long foundBytes;

    /** Orphans removed. */
    private long deletedCount;

    /** Orphans that changed before they could be removed. */
    private long changedCount;

    /** Orphans that could not be removed. */
    private long failedCount;

    /** Rows without a file. */
    private long danglingCount;

    void referenced() {

        referencedCount++;
    }

    void young() {

        youngCount++;
    }

    void found(final long size) {

        foundCount++;
        foundBytes += size;
    }

    void deleted() {

        deletedCount++;
    }

    void changed() {

        changedCount++;
    }

    void failed() {

        failedCount++;
    }

    void dangling() {

        danglingCount++;
    }

    void refused(final String bucket) {

        refusedBuckets.add(bucket);
    }

    ReconcileSummary summary() {

        return new ReconcileSummary(referencedCount, youngCount,
            new OrphanTotals(foundCount, foundBytes, deletedCount, changedCount, failedCount), danglingCount,
            refusedBuckets);
    }
}
