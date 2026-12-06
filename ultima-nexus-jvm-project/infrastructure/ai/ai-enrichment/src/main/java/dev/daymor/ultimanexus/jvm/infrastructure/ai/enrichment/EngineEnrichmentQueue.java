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

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnqueueResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReactiveEnrichmentQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The {@link ReactiveEnrichmentQueuePort} application code calls, served by the engine.
 *
 * {@snippet :
 *
 * ReactiveEnrichmentQueuePort enrichment = new EngineEnrichmentQueue(engine);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EngineEnrichmentQueue implements ReactiveEnrichmentQueuePort {

    /** The engine that queues the rows. */
    private final EnrichmentEngine engine;

    /**
     * Creates the port.
     *
     * @param enrichmentEngine the engine.
     */
    public EngineEnrichmentQueue(final EnrichmentEngine enrichmentEngine) {

        this.engine = Objects.requireNonNull(enrichmentEngine, "engine");
    }

    @Override
    public Flow.Publisher<EnqueueResult> enqueue(final String source, final List<String> ids) {

        return ReactorFlow.toFlow(engine.enqueue(source, ids));
    }
}
