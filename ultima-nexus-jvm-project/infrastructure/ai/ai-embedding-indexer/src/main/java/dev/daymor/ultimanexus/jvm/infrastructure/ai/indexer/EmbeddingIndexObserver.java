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

/**
 * Records what the indexer did, without ever seeing a text or a vector.
 *
 * {@snippet :
 *
 * EmbeddingIndexObserver observer = EmbeddingIndexObserver.NONE;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface EmbeddingIndexObserver {

    /** The observer that records nothing. */
    EmbeddingIndexObserver NONE = new EmbeddingIndexObserver() {

        @Override
        public void rows(final String source, final String outcome, final int count) {

            // Nothing to record.
        }

        @Override
        public void sweep(final String source, final String reason) {

            // Nothing to record.
        }
    };

    /**
     * Counts rows by outcome: {@code embedded}, {@code removed}, {@code unavailable} or {@code paused}.
     *
     * {@snippet :
     *
     * observer.rows("tracks", "embedded", 50);
     * }
     *
     * @param source  the collection name.
     * @param outcome the outcome.
     * @param count   the rows.
     */
    void rows(String source, String outcome, int count);

    /**
     * Counts a sweep by the reason it stopped.
     *
     * {@snippet :
     *
     * observer.sweep("tracks", "QUEUED");
     * }
     *
     * @param source the collection name.
     * @param reason the reason.
     */
    void sweep(String source, String reason);

    /**
     * Counts a request to embed rows again by the reason it stopped. It records nothing by default.
     *
     * {@snippet :
     *
     * observer.reprocess("tracks", "QUEUED");
     * }
     *
     * @param source the collection name.
     * @param reason the reason.
     */
    default void reprocess(final String source, final String reason) {

        // Nothing to record unless an observer overrides it.
    }
}
