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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnqueueResult;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;

/**
 * The answer of the enqueue route.
 *
 * {@snippet :
 *
 * EnqueueView view = EnqueueView.of(result, run);
 * }
 *
 * @param  name     the source name.
 * @param  reason   {@code QUEUED}, {@code NOTHING_PENDING} or {@code QUOTA_EXHAUSTED}.
 * @param  batches  the batches offered to the job queue.
 * @param  queued   the rows in those batches.
 * @param  skipped  the rows that already had a value.
 * @param  deferred the rows left to the sweep because the quota had no room.
 * @param  resumeAt when the quota opens again, set when rows were deferred and the instant is known.
 * @param  run      the run that follows the queued batches.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record EnqueueView(
    String name, String reason, int batches, int queued, int skipped, int deferred, @Nullable Instant resumeAt,
    RunRef run) {

    /**
     * Creates the view of an enqueue.
     *
     * {@snippet :
     *
     * EnqueueView view = EnqueueView.of(result, run);
     * }
     *
     * @param  result the enqueue.
     * @param  run    the run that follows its batches.
     * @return        the view.
     */
    public static EnqueueView of(final EnqueueResult result, final RunRef run) {

        return new EnqueueView(result.source(), result.reason().name(), result.batches(), result.queued(),
            result.skipped(), result.deferred(), result.resumeAt(), run);
    }
}
