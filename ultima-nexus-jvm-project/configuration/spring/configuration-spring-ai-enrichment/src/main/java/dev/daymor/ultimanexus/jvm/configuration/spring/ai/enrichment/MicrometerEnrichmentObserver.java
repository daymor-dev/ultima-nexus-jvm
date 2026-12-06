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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.micrometer.core.instrument.MeterRegistry;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentObserver;

/**
 * Counts rows, sweeps and enqueues as Micrometer counters tagged with the source name; it never sees a value.
 *
 * {@snippet :
 *
 * EnrichmentObserver observer = new MicrometerEnrichmentObserver(registry);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MicrometerEnrichmentObserver implements EnrichmentObserver {

    /** The tag naming the reason. */
    private static final String REASON = "reason";

    /** The tag naming the source. */
    private static final String SOURCE = "source";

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
    public MicrometerEnrichmentObserver(final MeterRegistry meterRegistry) {

        this.registry = meterRegistry;
    }

    @Override
    public void items(final String source, final String outcome, final int count) {

        registry.counter("ultima.nexus.ai.enrichment.items", SOURCE, source, "outcome", outcome).increment(count);
    }

    @Override
    public void sweep(final String source, final String reason) {

        registry.counter("ultima.nexus.ai.enrichment.sweeps", SOURCE, source, REASON, reason).increment();
    }

    @Override
    public void enqueue(final String source, final String reason) {

        registry.counter("ultima.nexus.ai.enrichment.enqueues", SOURCE, source, REASON, reason).increment();
    }

    @Override
    public void reprocess(final String source, final String reason) {

        registry.counter("ultima.nexus.ai.enrichment.reprocesses", SOURCE, source, REASON, reason).increment();
    }
}
