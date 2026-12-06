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
import java.util.Set;

import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reads the rows of a batch when it runs: the rows still pending, or, for a reprocess batch, the named rows whatever
 * their value, the rows an owner removed the value of only when the batch was queued with that explicit flag.
 */
final class BatchRows {

    private BatchRows() {

        // Not instantiable
    }

    static <I> Flux<I> of(final EnrichmentSource<I, ?, ?, ?> source, final BatchPayload payload) {

        final List<String> ids = payload.ids();
        final BatchMode mode = payload.mode();

        if (!mode.reprocess()) {

            return ReactorFlow.toFlux(source.stillPending(ids));
        }

        final Set<String> asked = Set.copyOf(ids);

        return Flux
            .defer(() -> source.reprocessing()
                .map(reprocessing -> ReactorFlow.toFlux(reprocessing.rows(ids, mode.reverted())))
                .orElseGet(() -> Flux.error(
                    new NonRetryableJobException("A reprocess batch was queued for a source that does not offer it."))))
            .filter(row -> asked.contains(source.idOf(row)));
    }
}
