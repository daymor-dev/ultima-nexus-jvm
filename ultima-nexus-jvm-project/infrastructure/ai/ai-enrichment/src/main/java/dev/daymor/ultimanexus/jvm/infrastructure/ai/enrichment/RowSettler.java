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

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentStamp;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Settles one row of a batch: validates the value the model gave, stores it when it is valid, and says why when it is
 * not.
 */
final class RowSettler {

    /** Reports what could not be stored. */
    private static final Logger LOG = LoggerFactory.getLogger(RowSettler.class);

    /** The detail of a row the model skipped. */
    private static final String UNANSWERED_DETAIL = "";

    /** The detail of a row whose store failed. */
    private static final String STORE_FAILED = "the value could not be stored";

    /** The detail of a row whose validation threw. */
    private static final String VALIDATION_FAILED = "the value could not be validated";

    private RowSettler() {

        // Not instantiable
    }

    static <I, C, A, R> Mono<Outcome> settle(
        final EnrichmentSource<I, C, A, R> source, final C context, final String id, final I row,
        final @Nullable R value, final EnrichmentStamp stamp) {

        if (value == null) {

            return Mono.just(Outcome.rejected(new Rejection(id, Rejection.Reason.UNANSWERED, UNANSWERED_DETAIL)));
        }
        return Mono.fromSupplier(() -> source.invalid(context, row, value))
            .onErrorReturn(Optional.of(VALIDATION_FAILED))
            .flatMap(problem -> {

                if (problem.isPresent()) {

                    return Mono.just(Outcome.rejected(new Rejection(id, Rejection.Reason.INVALID, problem.get())));
                }
                return store(source, context, id, row, value, stamp);
            });
    }

    private static <I, C, A, R> Mono<Outcome> store(
        final EnrichmentSource<I, C, A, R> source, final C context, final String id, final I row, final R value,
        final EnrichmentStamp stamp) {

        return Mono.defer(() -> ReactorFlow.toMono(source.store(context, row, value, stamp)))
            .then(Mono.just(Outcome.STORED))
            .onErrorResume(failure -> {

                if (LOG.isWarnEnabled()) {

                    LOG.warn("An enrichment value of source {} could not be stored for row {}.",
                        source.definition().name(), id, failure);
                }
                return Mono.just(Outcome.rejected(new Rejection(id, Rejection.Reason.INVALID, STORE_FAILED)));
            });
    }
}
