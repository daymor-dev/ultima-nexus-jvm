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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Counts what a batch did, logs the totals (never a value) and hands the rows that got no value to the source.
 */
final class BatchReport {

    /** Reports the totals. */
    private static final Logger LOG = LoggerFactory.getLogger(BatchReport.class);

    /** The recorder of counts. */
    private final EnrichmentObserver observer;

    BatchReport(final EnrichmentObserver recorder) {

        this.observer = recorder;
    }

    Mono<Void> send(final EnrichmentSource<?, ?, ?, ?> source, final List<Outcome> outcomes) {

        final String name = source.definition().name();
        final List<Rejection> rejections = outcomes.stream().map(Outcome::rejection).filter(Objects::nonNull).toList();
        final long unanswered
            = rejections.stream().filter(rejection -> rejection.reason() == Rejection.Reason.UNANSWERED).count();

        observer.items(name, "stored", outcomes.size() - rejections.size());
        observer.items(name, "invalid", rejections.size() - (int) unanswered);
        observer.items(name, "unanswered", (int) unanswered);

        if (LOG.isInfoEnabled()) {

            LOG.info("Enrichment {}: {} asked, {} stored, {} not stored.", name, outcomes.size(),
                outcomes.size() - rejections.size(), rejections.size());
        }

        if (rejections.isEmpty()) {

            return Mono.empty();
        }
        return ReactorFlow.toMono(source.rejected(rejections));
    }
}
