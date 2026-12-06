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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.micrometer.core.instrument.MeterRegistry;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexObserver;

/**
 * Counts rows and sweeps as Micrometer counters tagged with the collection name; it never sees a text or a vector.
 *
 * {@snippet :
 *
 * EmbeddingIndexObserver observer = new MicrometerEmbeddingIndexObserver(registry);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MicrometerEmbeddingIndexObserver implements EmbeddingIndexObserver {

    /** The tag naming the collection. */
    private static final String SOURCE = "source";

    /** The tag naming the reason. */
    private static final String REASON = "reason";

    /** The registry the counters go to. */
    private final MeterRegistry registry;

    /**
     * Creates the observer.
     *
     * @param meterRegistry the registry.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "MeterRegistry is an injected singleton shared bean, not encapsulated state.")
    public MicrometerEmbeddingIndexObserver(final MeterRegistry meterRegistry) {

        this.registry = meterRegistry;
    }

    @Override
    public void rows(final String source, final String outcome, final int count) {

        registry.counter("ultima.nexus.ai.embedding.rows", SOURCE, source, "outcome", outcome).increment(count);
    }

    @Override
    public void sweep(final String source, final String reason) {

        registry.counter("ultima.nexus.ai.embedding.sweeps", SOURCE, source, REASON, reason).increment();
    }

    @Override
    public void reprocess(final String source, final String reason) {

        registry.counter("ultima.nexus.ai.embedding.reprocesses", SOURCE, source, REASON, reason).increment();
    }
}
