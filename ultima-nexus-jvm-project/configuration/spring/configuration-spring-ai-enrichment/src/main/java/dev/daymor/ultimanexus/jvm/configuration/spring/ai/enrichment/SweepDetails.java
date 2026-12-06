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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.SweepResult;

/**
 * What a scheduled sweep of a source did, as the detail kept with the run.
 *
 * <p>
 * The sweep already counts the batches it offered and the rows in them; this names them, so a run that found no row
 * lacking a value says {@code NOTHING_PENDING} instead of looking like a run that did nothing, and a run the quota
 * stopped says when the quota opens again. No row, identifier or value is carried.
 * </p>
 *
 * {@snippet :
 *
 * ScheduleRunDetail detail = SweepDetails.of(SweepResult.nothingPending("track-tags"));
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

    private SweepDetails() {

        // Not instantiable
    }

    /**
     * Describes a sweep.
     *
     * @param  result what the sweep did.
     * @return        the detail.
     */
    static ScheduleRunDetail of(final SweepResult result) {

        final Map<String, Long> counts = Map.of(BATCHES, (long) result.batches(), QUEUED, (long) result.items());

        return switch (result.reason()) {

            case QUEUED -> ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, counts);
            case NOTHING_PENDING -> ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, counts);
            case QUOTA_EXHAUSTED -> ScheduleRunDetail.quotaExhausted(counts, result.resumeAt());
        };
    }
}
