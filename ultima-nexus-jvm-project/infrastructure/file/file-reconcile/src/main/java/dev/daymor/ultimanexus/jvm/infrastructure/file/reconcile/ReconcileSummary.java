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

import java.util.List;

/**
 * Totals of one reconciliation.
 *
 * @param  referenced     how many stored files a row refers to.
 * @param  young          how many unreferenced files were left alone for being younger than the grace period.
 * @param  orphans        what the orphans found add up to.
 * @param  danglingRows   how many rows name a file that does not exist.
 * @param  refusedBuckets the buckets whose orphans were not removed because their tables record no key.
 * @author                Malcolm Rozé
 * @see                   FileReconciler
 * @since                 0.9.0
 */
public record ReconcileSummary(
    long referenced, long young, OrphanTotals orphans, long danglingRows, List<String> refusedBuckets) {

    /**
     * Canonical constructor keeping an immutable list.
     *
     * @param referenced     the referenced files.
     * @param young          the files left alone for their age.
     * @param orphans        the orphans' totals.
     * @param danglingRows   the rows without a file.
     * @param refusedBuckets the refused buckets.
     */
    public ReconcileSummary {

        refusedBuckets = List.copyOf(refusedBuckets);
    }

    /**
     * Tells whether the store and the tables agree.
     *
     * @return {@code true} when there is nothing left to do: no orphan remains, no row lacks its file, and nothing
     *         failed or was refused.
     */
    public boolean clean() {

        return orphans.found() == orphans.deleted() && danglingRows == 0 && refusedBuckets.isEmpty();
    }

    /**
     * Tells whether something went wrong beyond finding differences.
     *
     * @return {@code true} when a removal failed or a bucket was refused.
     */
    public boolean failedOrRefused() {

        return orphans.failed() > 0 || !refusedBuckets.isEmpty();
    }
}
