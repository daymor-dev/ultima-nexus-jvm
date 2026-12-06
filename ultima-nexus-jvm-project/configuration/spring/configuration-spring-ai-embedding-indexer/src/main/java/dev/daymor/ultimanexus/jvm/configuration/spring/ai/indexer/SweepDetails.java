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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexSweep;

/**
 * What a scheduled sweep of a collection did, as the detail kept with the run.
 *
 * <p>
 * The sweep already counts the batches it offered, the rows in them and the vectors it removed; this names them, so a
 * run where every row has a current vector says {@code NOTHING_PENDING}, a switched-off collection says
 * {@code PAUSED} (nothing was read, queued or removed), and a run the embedding quota stopped says when it opens
 * again. A run that only removed vectors of rows that are gone did work, so it is {@code COMPLETED}. No row,
 * identifier or value is carried.
 * </p>
 *
 * {@snippet :
 *
 * ScheduleRunDetail detail = SweepDetails.of(IndexSweep.paused("tracks"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SweepDetails {

    /** The count of batches offered to the job queue. */
    static final String BATCHES = "batches";

    /** The count of rows in those batches. */
    static final String QUEUED = "queued";

    /** The count of vectors removed because their row is gone. */
    static final String REMOVED = "removed";

    private SweepDetails() {

        // Not instantiable
    }

    /**
     * Describes a sweep.
     *
     * @param  sweep what the sweep did.
     * @return       the detail.
     */
    static ScheduleRunDetail of(final IndexSweep sweep) {

        final Map<String, Long> counts
            = Map.of(BATCHES, (long) sweep.batches(), QUEUED, (long) sweep.items(), REMOVED, (long) sweep.removed());

        return switch (sweep.reason()) {

            case QUEUED -> ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, counts);
            case NOTHING_PENDING -> ScheduleRunDetail.of(nothingOrRemoved(sweep), counts);
            case QUOTA_EXHAUSTED -> ScheduleRunDetail.quotaExhausted(counts, sweep.resumeAt());
            case PAUSED -> ScheduleRunDetail.of(ScheduleRunDetail.Reason.PAUSED, counts);
        };
    }

    private static ScheduleRunDetail.Reason nothingOrRemoved(final IndexSweep sweep) {

        if (sweep.removed() > 0) {

            return ScheduleRunDetail.Reason.COMPLETED;
        }
        return ScheduleRunDetail.Reason.NOTHING_PENDING;
    }
}
