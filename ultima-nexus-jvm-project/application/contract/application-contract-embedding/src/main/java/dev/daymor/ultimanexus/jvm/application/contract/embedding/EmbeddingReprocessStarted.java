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

package dev.daymor.ultimanexus.jvm.application.contract.embedding;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;

/**
 * What the reprocess route of an embedding collection answers: the {@link EmbeddingReprocessResult} fields and the
 * run that follows the batches it queued.
 *
 * <p>
 * The answer is flat: every field of the result keeps its name and meaning, and {@code run} is added. Follow the
 * run with {@code RunProgressClient} until it ends; for a request that queued nothing the run ends at once as
 * {@code NOT_NEEDED}.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingReprocessStarted started = EmbeddingReprocessStarted.of(result, run);
 *
 * EmbeddingReprocessResult same = started.result();
 * }
 *
 * @param  reason    why the request ended as it did.
 * @param  batches   the batches queued; one embedding request each.
 * @param  queued    the rows in those batches.
 * @param  skipped   the named rows that do not exist.
 * @param  deferred  the rows left out because the quota had no room.
 * @param  nextAfter where the next page of "all rows" starts, {@code null} at the end.
 * @param  resumeAt  when the quota opens again, set when rows were deferred.
 * @param  run       the run that follows the queued batches.
 * @author           Malcolm Rozé
 * @see              EmbeddingReprocessResult
 * @since            0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record EmbeddingReprocessStarted(
    EmbeddingReprocessResult.Reason reason, int batches, int queued, int skipped, int deferred,
    @Nullable String nextAfter, @Nullable Instant resumeAt, RunRef run) {

    /**
     * Rejects {@code null} components.
     *
     * @param reason    the reason.
     * @param batches   the batches.
     * @param queued    the rows queued.
     * @param skipped   the rows skipped.
     * @param deferred  the rows deferred.
     * @param nextAfter the next cursor.
     * @param resumeAt  when the quota opens again.
     * @param run       the run that follows the batches.
     */
    public EmbeddingReprocessStarted {

        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(run, "run");
    }

    /**
     * Joins a result with the run that follows it.
     *
     * {@snippet :
     *
     * EmbeddingReprocessStarted started = EmbeddingReprocessStarted.of(result, run);
     * }
     *
     * @param  result what the request queued.
     * @param  run    the run that follows it.
     * @return        the answer.
     */
    public static EmbeddingReprocessStarted of(final EmbeddingReprocessResult result, final RunRef run) {

        return new EmbeddingReprocessStarted(result.reason(), result.batches(), result.queued(), result.skipped(),
            result.deferred(), result.nextAfter(), result.resumeAt(), run);
    }

    /**
     * Returns the result without the run.
     *
     * {@snippet :
     *
     * EmbeddingReprocessResult result = started.result();
     * }
     *
     * @return the result.
     */
    public EmbeddingReprocessResult result() {

        return new EmbeddingReprocessResult(reason, batches, queued, skipped, deferred, nextAfter, resumeAt);
    }
}
