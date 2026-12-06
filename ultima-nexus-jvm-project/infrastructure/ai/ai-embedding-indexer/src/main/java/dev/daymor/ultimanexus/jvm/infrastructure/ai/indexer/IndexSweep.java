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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * What one sweep of a collection did.
 *
 * {@snippet :
 *
 * IndexSweep sweep = indexer.sweep("tracks").block();
 * }
 *
 * @param  source   the collection name.
 * @param  reason   why the sweep stopped where it did; {@code PAUSED} when the source is switched off.
 * @param  batches  the batches offered to the job queue.
 * @param  items    the rows in those batches.
 * @param  removed  the vectors removed because their row is gone or has no text any more.
 * @param  resumeAt when the embedding quota opens again, set only when it is spent.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record IndexSweep(
    String source, Reason reason, int batches, int items, int removed, @Nullable Instant resumeAt) {

    /**
     * Rejects {@code null} components.
     *
     * @param source   the collection name.
     * @param reason   the reason.
     * @param batches  the batches.
     * @param items    the rows.
     * @param removed  the vectors removed.
     * @param resumeAt when the quota opens.
     */
    public IndexSweep {

        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(reason, "reason");
    }

    /**
     * Creates the result of a collection that is switched off.
     *
     * {@snippet :
     *
     * IndexSweep sweep = IndexSweep.paused("tracks");
     * }
     *
     * @param  source the collection name.
     * @return        a sweep that did nothing, with reason {@link Reason#PAUSED}.
     */
    public static IndexSweep paused(final String source) {

        return new IndexSweep(source, Reason.PAUSED, 0, 0, 0, null);
    }

    /** Why a sweep stopped where it did. */
    public enum Reason {

        /** Batches were offered to the job queue. */
        QUEUED,

        /** Every live row has a current vector. */
        NOTHING_PENDING,

        /** The embedding quota is spent: nothing was queued. */
        QUOTA_EXHAUSTED,

        /** The collection is switched off ({@code EmbeddingSource.enabled()}): nothing was read, queued or removed. */
        PAUSED
    }
}
