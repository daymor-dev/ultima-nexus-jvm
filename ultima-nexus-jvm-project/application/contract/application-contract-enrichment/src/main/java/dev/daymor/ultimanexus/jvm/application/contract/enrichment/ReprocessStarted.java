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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;

/**
 * What the reprocess route answers: the {@link ReprocessResult} fields and the run that follows the queued batches.
 *
 * <p>
 * The route's JSON is the result's JSON with one more member, {@code run}; a client follows the run with
 * {@code RunProgressClient} until its state is terminal. A request that queued nothing still names a run, which reads
 * {@code NOT_NEEDED}.
 * </p>
 *
 * {@snippet :
 *
 * ReprocessStarted started = client.reprocess("track-tags", ReprocessRequest.ofIds(List.of("42")));
 *
 * RunRef run = started.run();
 * }
 *
 * @param  reason          why the request ended as it did.
 * @param  batches         the batches queued; one model call each.
 * @param  queued          the rows in those batches.
 * @param  skippedReverted the named rows left alone because they are reverted.
 * @param  deferred        the rows left out because the quota had no room.
 * @param  nextAfter       where the next page of "all rows" starts, {@code null} at the end.
 * @param  resumeAt        when the quota opens again, set when rows were deferred.
 * @param  run             the run that follows the queued batches.
 * @author                 Malcolm Rozé
 * @see                    ReprocessResult
 * @since                  0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record ReprocessStarted(
    ReprocessResult.Reason reason, int batches, int queued, int skippedReverted, int deferred,
    @Nullable String nextAfter, @Nullable Instant resumeAt, RunRef run) {

    /**
     * Rejects {@code null} components and negative counts.
     *
     * @param reason          the reason.
     * @param batches         the batches.
     * @param queued          the rows queued.
     * @param skippedReverted the reverted rows left alone.
     * @param deferred        the rows deferred.
     * @param nextAfter       the next cursor.
     * @param resumeAt        when the quota opens again.
     * @param run             the run that follows the batches.
     */
    public ReprocessStarted {

        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(run, "run");

        if (batches < 0 || queued < 0 || skippedReverted < 0 || deferred < 0) {

            throw new IllegalArgumentException("counts must not be negative");
        }
    }

    /**
     * Joins a result with the run that follows it.
     *
     * {@snippet :
     *
     * ReprocessStarted started = ReprocessStarted.of(result, run);
     * }
     *
     * @param  result what the request did.
     * @param  run    the run that follows its batches.
     * @return        the answer.
     */
    public static ReprocessStarted of(final ReprocessResult result, final RunRef run) {

        return new ReprocessStarted(result.reason(), result.batches(), result.queued(), result.skippedReverted(),
            result.deferred(), result.nextAfter(), result.resumeAt(), run);
    }

    /**
     * Returns the result without the run.
     *
     * {@snippet :
     *
     * ReprocessResult result = started.result();
     * }
     *
     * @return the result fields.
     */
    public ReprocessResult result() {

        return new ReprocessResult(reason, batches, queued, skippedReverted, deferred, nextAfter, resumeAt);
    }
}
