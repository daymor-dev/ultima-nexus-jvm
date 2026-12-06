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

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichedItem;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentStamp;

/**
 * Settles the answer of a batch: keeps the rows the model was asked about, validates and stores each valid value, and
 * reports every row that got no value to the source.
 */
final class BatchSettler {

    /** The time source for the stamp. */
    private final Clock clock;

    /** Reports the outcome of a batch. */
    private final BatchReport report;

    BatchSettler(final Clock timeSource, final EnrichmentObserver recorder) {

        this.clock = timeSource;
        this.report = new BatchReport(recorder);
    }

    <I, C, A, R> Mono<Void> settle(
        final EnrichmentSource<I, C, A, R> source, final C context, final List<I> rows, final AiResponse<A> response) {

        final EnrichmentStamp stamp
            = new EnrichmentStamp(response.model(), source.definition().promptVersion(), clock.instant());
        final Map<String, I> asked = new LinkedHashMap<>();
        final Map<String, R> answered = new LinkedHashMap<>();

        for (final I row: rows) {

            asked.putIfAbsent(source.idOf(row), row);
        }

        for (final EnrichedItem<R> item: source.items(response.value())) {

            if (asked.containsKey(item.id())) {

                answered.putIfAbsent(item.id(), item.value());
            }
        }
        return Flux.fromIterable(asked.entrySet())
            .concatMap(entry -> RowSettler.settle(source, context, entry.getKey(), entry.getValue(),
                answered.get(entry.getKey()), stamp))
            .collectList()
            .flatMap(outcomes -> report.send(source, outcomes));
    }
}
