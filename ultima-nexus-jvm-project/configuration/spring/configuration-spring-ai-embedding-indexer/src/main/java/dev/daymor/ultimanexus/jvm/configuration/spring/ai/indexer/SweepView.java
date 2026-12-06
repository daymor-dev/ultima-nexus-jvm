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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexSweep;

/**
 * The answer of the run-now route.
 *
 * {@snippet :
 *
 * SweepView view = SweepView.of(sweep, run);
 * }
 *
 * @param  name     the collection name.
 * @param  reason   {@code QUEUED}, {@code NOTHING_PENDING}, {@code QUOTA_EXHAUSTED} or {@code PAUSED}.
 * @param  batches  the batches offered to the job queue.
 * @param  items    the rows in those batches.
 * @param  removed  the vectors removed because their row is gone.
 * @param  resumeAt when the embedding quota opens again, set only when it is spent.
 * @param  run      the run that follows the queued batches.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record SweepView(
    String name, String reason, int batches, int items, int removed, @Nullable Instant resumeAt, RunRef run) {

    /**
     * Creates the view of a sweep.
     *
     * {@snippet :
     *
     * SweepView view = SweepView.of(sweep, run);
     * }
     *
     * @param  sweep the sweep.
     * @param  run   the run that follows its batches.
     * @return       the view.
     */
    public static SweepView of(final IndexSweep sweep, final RunRef run) {

        return new SweepView(sweep.source(), sweep.reason().name(), sweep.batches(), sweep.items(), sweep.removed(),
            sweep.resumeAt(), run);
    }
}
