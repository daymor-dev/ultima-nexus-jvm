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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * What one sweep of a source did.
 *
 * {@snippet :
 *
 * SweepResult result = SweepResult.nothingPending("track-tags");
 * }
 *
 * @param  source   the source name.
 * @param  reason   why the sweep ended as it did.
 * @param  batches  the batches offered to the job queue.
 * @param  items    the rows in those batches.
 * @param  resumeAt when the quota opens again, set for {@link Reason#QUOTA_EXHAUSTED}.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record SweepResult(String source, Reason reason, int batches, int items, @Nullable Instant resumeAt) {

    /**
     * Rejects {@code null} components.
     *
     * @param source   the source name.
     * @param reason   the reason.
     * @param batches  the batches.
     * @param items    the rows.
     * @param resumeAt when the quota opens again.
     */
    public SweepResult {

        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(reason, "reason");
    }

    /**
     * A sweep that found no row to enrich.
     *
     * {@snippet :
     *
     * SweepResult result = SweepResult.nothingPending("track-tags");
     * }
     *
     * @param  source the source name.
     * @return        the result.
     */
    public static SweepResult nothingPending(final String source) {

        return new SweepResult(source, Reason.NOTHING_PENDING, 0, 0, null);
    }

    /**
     * Why a sweep ended.
     *
     * {@snippet :
     *
     * boolean spent = result.reason() == SweepResult.Reason.QUOTA_EXHAUSTED;
     * }
     */
    public enum Reason {

        /** Batches were offered to the job queue. */
        QUEUED,

        /** No row lacks a value. */
        NOTHING_PENDING,

        /** The quota leaves no room; nothing was read or queued. */
        QUOTA_EXHAUSTED
    }
}
