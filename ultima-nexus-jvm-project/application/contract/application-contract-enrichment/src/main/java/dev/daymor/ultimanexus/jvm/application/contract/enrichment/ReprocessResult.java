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

/**
 * What one reprocess request did, so the caller knows what it costs before anything is asked of the model.
 *
 * <p>
 * Every batch queued is one model call when it runs, so {@code batches} is the number of model calls the request
 * queued and {@code queued} the rows they cover. {@code skippedReverted} counts named rows left alone because an owner
 * removed their AI value and the request did not say to redo those. {@code deferred} counts rows the quota had no room
 * for: they were not queued, ask again from {@code nextAfter} (or the same rows) once the quota opens at
 * {@code resumeAt}. For "all rows" {@code nextAfter} is where the next page starts, {@code null} when the source has no
 * more rows after this page.
 * </p>
 *
 * {@snippet :
 *
 * ReprocessResult result = engine.reprocess("track-tags", ReprocessRequest.ofIds(List.of("42"))).block();
 * }
 *
 * @param  reason          why the request ended as it did.
 * @param  batches         the batches queued; one model call each.
 * @param  queued          the rows in those batches.
 * @param  skippedReverted the named rows left alone because they are reverted.
 * @param  deferred        the rows left out because the quota had no room.
 * @param  nextAfter       where the next page of "all rows" starts, {@code null} at the end.
 * @param  resumeAt        when the quota opens again, set when rows were deferred.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record ReprocessResult(
    Reason reason, int batches, int queued, int skippedReverted, int deferred, @Nullable String nextAfter,
    @Nullable Instant resumeAt) {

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
     */
    public ReprocessResult {

        Objects.requireNonNull(reason, "reason");

        if (batches < 0 || queued < 0 || skippedReverted < 0 || deferred < 0) {

            throw new IllegalArgumentException("counts must not be negative");
        }
    }

    /**
     * A request with no row to redo.
     *
     * {@snippet :
     *
     * ReprocessResult result = ReprocessResult.nothingToDo(1);
     * }
     *
     * @param  skippedReverted the named rows left alone because they are reverted.
     * @return                 the result.
     */
    public static ReprocessResult nothingToDo(final int skippedReverted) {

        return new ReprocessResult(Reason.NOTHING_TO_DO, 0, 0, skippedReverted, 0, null, null);
    }

    /**
     * Why a reprocess request ended.
     *
     * {@snippet :
     *
     * boolean later = result.reason() == ReprocessResult.Reason.QUOTA_EXHAUSTED;
     * }
     */
    public enum Reason {

        /** Batches were queued; rows beyond the quota, if any, are deferred. */
        QUEUED,

        /** No row is left to redo. */
        NOTHING_TO_DO,

        /** The quota leaves no room: nothing was queued, every row is deferred. */
        QUOTA_EXHAUSTED
    }
}
