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
 * What one enqueue by identifier did.
 *
 * <p>
 * Every identifier asked for is counted once: {@code queued} went to the job queue now, {@code skipped} already had a
 * value (or is in the source's rejection cool-off) and needs nothing, {@code deferred} still lacks a value but the
 * quota left no room, so the next sweep picks it up.
 * </p>
 *
 * {@snippet :
 *
 * EnqueueResult result = EnqueueResult.nothingPending("track-tags", 1);
 * }
 *
 * @param  source   the source name.
 * @param  reason   why the enqueue ended as it did.
 * @param  batches  the batches offered to the job queue.
 * @param  queued   the rows in those batches.
 * @param  skipped  the rows that needed no value.
 * @param  deferred the rows left to the sweep because the quota had no room.
 * @param  resumeAt when the quota opens again, set when rows were deferred.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record EnqueueResult(
    String source, Reason reason, int batches, int queued, int skipped, int deferred, @Nullable Instant resumeAt) {

    /**
     * Rejects {@code null} components and negative counts.
     *
     * @param source   the source name.
     * @param reason   the reason.
     * @param batches  the batches.
     * @param queued   the rows queued.
     * @param skipped  the rows skipped.
     * @param deferred the rows deferred.
     * @param resumeAt when the quota opens again.
     */
    public EnqueueResult {

        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(reason, "reason");

        if (batches < 0 || queued < 0 || skipped < 0 || deferred < 0) {

            throw new IllegalArgumentException("counts must not be negative");
        }
    }

    /**
     * An enqueue whose rows all had a value already.
     *
     * {@snippet :
     *
     * EnqueueResult result = EnqueueResult.nothingPending("track-tags", 3);
     * }
     *
     * @param  source  the source name.
     * @param  skipped the rows asked for.
     * @return         the result.
     */
    public static EnqueueResult nothingPending(final String source, final int skipped) {

        return new EnqueueResult(source, Reason.NOTHING_PENDING, 0, 0, skipped, 0, null);
    }

    /**
     * Why an enqueue ended.
     *
     * {@snippet :
     *
     * boolean later = result.reason() == EnqueueResult.Reason.QUOTA_EXHAUSTED;
     * }
     */
    public enum Reason {

        /** Batches were offered to the job queue; rows beyond the quota, if any, are deferred. */
        QUEUED,

        /** No row asked for lacks a value. */
        NOTHING_PENDING,

        /** The quota leaves no room; every pending row is deferred to the sweep and nothing was queued. */
        QUOTA_EXHAUSTED
    }
}
