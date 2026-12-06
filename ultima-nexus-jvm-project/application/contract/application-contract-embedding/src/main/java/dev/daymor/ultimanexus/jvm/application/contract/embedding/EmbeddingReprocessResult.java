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

/**
 * What one request to embed rows again did, so the caller knows what it costs before anything is embedded.
 *
 * <p>
 * Every batch queued is one embedding request when it runs, so {@code batches} is the number of embedding requests
 * queued and {@code queued} the rows they cover. {@code skipped} counts named rows that do not exist. {@code deferred}
 * counts rows the quota had no room for: they were not queued, ask again from {@code nextAfter} (or the same rows) once
 * the quota opens at {@code resumeAt}. For "all rows" {@code nextAfter} is where the next page starts, {@code null}
 * when
 * the collection has no more rows after this page.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingReprocessResult result = EmbeddingReprocessResult.nothingToDo(1);
 * }
 *
 * @param  reason    why the request ended as it did.
 * @param  batches   the batches queued; one embedding request each.
 * @param  queued    the rows in those batches.
 * @param  skipped   the named rows that do not exist.
 * @param  deferred  the rows left out because the quota had no room.
 * @param  nextAfter where the next page of "all rows" starts, {@code null} at the end.
 * @param  resumeAt  when the quota opens again, set when rows were deferred.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record EmbeddingReprocessResult(
    Reason reason, int batches, int queued, int skipped, int deferred, @Nullable String nextAfter,
    @Nullable Instant resumeAt) {

    /**
     * Rejects {@code null} components and negative counts.
     *
     * @param reason    the reason.
     * @param batches   the batches.
     * @param queued    the rows queued.
     * @param skipped   the rows skipped.
     * @param deferred  the rows deferred.
     * @param nextAfter the next cursor.
     * @param resumeAt  when the quota opens again.
     */
    public EmbeddingReprocessResult {

        Objects.requireNonNull(reason, "reason");

        if (batches < 0 || queued < 0 || skipped < 0 || deferred < 0) {

            throw new IllegalArgumentException("counts must not be negative");
        }
    }

    /**
     * A request with no row to embed.
     *
     * {@snippet :
     *
     * EmbeddingReprocessResult result = EmbeddingReprocessResult.nothingToDo(1);
     * }
     *
     * @param  skipped the named rows that do not exist.
     * @return         the result.
     */
    public static EmbeddingReprocessResult nothingToDo(final int skipped) {

        return new EmbeddingReprocessResult(Reason.NOTHING_TO_DO, 0, 0, skipped, 0, null, null);
    }

    /**
     * The result of a collection that is switched off: nothing was read or queued.
     *
     * {@snippet :
     *
     * EmbeddingReprocessResult result = EmbeddingReprocessResult.paused();
     * }
     *
     * @return the result.
     */
    public static EmbeddingReprocessResult paused() {

        return new EmbeddingReprocessResult(Reason.PAUSED, 0, 0, 0, 0, null, null);
    }

    /**
     * Why a request to embed rows again ended.
     *
     * {@snippet :
     *
     * boolean later = result.reason() == EmbeddingReprocessResult.Reason.QUOTA_EXHAUSTED;
     * }
     */
    public enum Reason {

        /** Batches were queued; rows beyond the quota, if any, are deferred. */
        QUEUED,

        /** No row is left to embed. */
        NOTHING_TO_DO,

        /** The embedding quota leaves no room: nothing was queued, every row is deferred. */
        QUOTA_EXHAUSTED,

        /** The collection is switched off ({@code EmbeddingSource.enabled()}): nothing was read or queued. */
        PAUSED
    }
}
