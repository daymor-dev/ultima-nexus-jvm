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

/**
 * Receives the counts of what the engine did, for metrics. It never sees a value, a prompt or an answer.
 *
 * {@snippet :
 *
 * EnrichmentObserver none = EnrichmentObserver.NONE;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface EnrichmentObserver {

    /** An observer that records nothing. */
    EnrichmentObserver NONE = new EnrichmentObserver() {

        @Override
        public void items(final String source, final String outcome, final int count) {

            // Nothing to record.
        }

        @Override
        public void sweep(final String source, final String reason) {

            // Nothing to record.
        }

        @Override
        public void enqueue(final String source, final String reason) {

            // Nothing to record.
        }
    };

    /**
     * Counts rows by outcome ({@code stored}, {@code invalid}, {@code unanswered}).
     *
     * {@snippet :
     *
     * observer.items("track-tags", "stored", 18);
     * }
     *
     * @param source  the source name.
     * @param outcome the outcome.
     * @param count   the rows.
     */
    void items(String source, String outcome, int count);

    /**
     * Counts a sweep by its reason.
     *
     * {@snippet :
     *
     * observer.sweep("track-tags", "QUEUED");
     * }
     *
     * @param source the source name.
     * @param reason the reason.
     */
    void sweep(String source, String reason);

    /**
     * Counts an enqueue by identifier, from the application or a trigger, by its reason.
     *
     * {@snippet :
     *
     * observer.enqueue("track-tags", "QUEUED");
     * }
     *
     * @param source the source name.
     * @param reason the reason.
     */
    void enqueue(String source, String reason);

    /**
     * Counts a reprocess request by its reason. It records nothing by default.
     *
     * {@snippet :
     *
     * observer.reprocess("track-tags", "QUEUED");
     * }
     *
     * @param source the source name.
     * @param reason the reason.
     */
    default void reprocess(final String source, final String reason) {

        // Nothing to record unless an observer overrides it.
    }
}
