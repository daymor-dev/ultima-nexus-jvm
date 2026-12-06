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

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The counters of the engine, tagged with the source and never with a value.
 */
@DisplayName("MicrometerEnrichmentObserver")
class MicrometerEnrichmentObserverTest {

    /** The source name. */
    private static final String SOURCE = "genres";

    /** The tag naming the source. */
    private static final String SOURCE_TAG = "source";

    /** The tag naming the reason. */
    private static final String REASON_TAG = "reason";

    /** The reason of a call that queued batches. */
    private static final String QUEUED = "QUEUED";

    /** The reason of a call stopped by the quota. */
    private static final String QUOTA_EXHAUSTED = "QUOTA_EXHAUSTED";

    /** The counter of the enqueues. */
    private static final String ENQUEUES = "ultima.nexus.ai.enrichment.enqueues";

    /** The outcome of a stored row. */
    private static final String STORED = "stored";

    /** The rows recorded as stored. */
    private static final int ROWS = 3;

    /** The registry. */
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    /** The observer. */
    private final MicrometerEnrichmentObserver observer = new MicrometerEnrichmentObserver(registry);

    @Test
    @DisplayName("should count enqueues by source and reason")
    void shouldCountEnqueuesWhenRecorded() {

        observer.enqueue(SOURCE, QUEUED);
        observer.enqueue(SOURCE, QUEUED);
        observer.enqueue(SOURCE, QUOTA_EXHAUSTED);

        assertThat(registry.get(ENQUEUES).tags(SOURCE_TAG, SOURCE, REASON_TAG, QUEUED).counter().count())
            .isEqualTo(2.0);
        assertThat(registry.get(ENQUEUES).tags(SOURCE_TAG, SOURCE, REASON_TAG, QUOTA_EXHAUSTED).counter().count())
            .isEqualTo(1.0);
    }

    @Test
    @DisplayName("should count sweeps by reason and rows by outcome")
    void shouldCountSweepsAndItemsWhenRecorded() {

        observer.sweep(SOURCE, QUEUED);
        observer.items(SOURCE, STORED, ROWS);

        assertThat(registry.get("ultima.nexus.ai.enrichment.sweeps").tags(REASON_TAG, QUEUED).counter().count())
            .isEqualTo(1.0);
        assertThat(registry.get("ultima.nexus.ai.enrichment.items").tags("outcome", STORED).counter().count())
            .isEqualTo(ROWS);
    }

    @Test
    @DisplayName("should count reprocess requests by source and reason, apart from the enqueues")
    void shouldCountReprocessesWhenRecorded() {

        observer.reprocess(SOURCE, QUEUED);
        observer.reprocess(SOURCE, QUEUED);

        assertThat(registry.get("ultima.nexus.ai.enrichment.reprocesses")
            .tags(SOURCE_TAG, SOURCE, REASON_TAG, QUEUED)
            .counter()
            .count()).isEqualTo(2.0);
        assertThat(registry.find(ENQUEUES).counter()).isNull();
    }
}
