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

import java.time.Duration;
import java.util.Objects;
import java.util.Set;

/**
 * What a reconciliation was asked to do.
 *
 * <p>
 * The default does nothing destructive: {@link #report()} lists, and removing needs {@link #removing(Duration)}
 * named explicitly. A file younger than the grace period is never removed, because an upload stores its bytes
 * before it records its row, so a young unreferenced file may be an upload in flight. The grace period has a
 * floor of one minute so that "no grace" cannot be requested by accident.
 * </p>
 *
 * {@snippet :
 *
 * ReconcileOptions.report();                                  // list only, 24 hours of grace
 * ReconcileOptions.removing(Duration.ofHours(48));            // remove what is unreferenced for two days
 * }
 *
 * @param  gracePeriod      how old an unreferenced file must be before it counts as an orphan.
 * @param  delete           whether the orphans found are removed.
 * @param  allowEmptyTables whether orphans may be removed from a bucket whose tables record no key at all, which
 *                          usually means the wrong database was read.
 * @param  buckets          the buckets to look at, or empty for every bucket the attachments declare.
 * @author                  Malcolm Rozé
 * @see                     FileReconciler
 * @since                   0.9.0
 */
public record ReconcileOptions(Duration gracePeriod, boolean delete, boolean allowEmptyTables, Set<String> buckets) {

    /** The grace period when none is named. */
    public static final Duration DEFAULT_GRACE_PERIOD = Duration.ofHours(24);

    /** The shortest grace period accepted. */
    public static final Duration MINIMUM_GRACE_PERIOD = Duration.ofMinutes(1);

    /**
     * Canonical constructor enforcing the grace period floor and an immutable bucket set.
     *
     * @param gracePeriod      the grace period.
     * @param delete           whether to remove.
     * @param allowEmptyTables whether an empty database may be trusted.
     * @param buckets          the buckets, or empty for all.
     */
    public ReconcileOptions {

        Objects.requireNonNull(gracePeriod, "gracePeriod");

        if (gracePeriod.compareTo(MINIMUM_GRACE_PERIOD) < 0) {

            throw new IllegalArgumentException(
                "The grace period must be at least " + MINIMUM_GRACE_PERIOD + ", not " + gracePeriod);
        }
        buckets = Set.copyOf(buckets);
    }

    /**
     * Lists only, with the default grace period.
     *
     * @return the options.
     */
    public static ReconcileOptions report() {

        return new ReconcileOptions(DEFAULT_GRACE_PERIOD, false, false, Set.of());
    }

    /**
     * Removes the orphans older than the grace period.
     *
     * @param  gracePeriod how old an unreferenced file must be.
     * @return             the options.
     */
    public static ReconcileOptions removing(final Duration gracePeriod) {

        return new ReconcileOptions(gracePeriod, true, false, Set.of());
    }
}
