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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.util.List;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The vector of a query: from the per-tenant cache, else embedded once through the governed embedding port.
 *
 * @param cache      remembers query vectors per tenant.
 * @param embeddings the governed embedding port.
 * @param model      the embedding model of the store.
 */
record QueryVectors(QueryVectorCache cache, ReactiveEmbeddingPort embeddings, String model) {

    /** One query is embedded at a time. */
    private static final int QUERY_COUNT = 1;

    /**
     * The vector of a query asked in a tenant.
     *
     * @param  tenant the tenant the request is bound to, {@code null} for none.
     * @param  query  the normalised query.
     * @return        its vector, or an {@link AiClientException} when the model answers with another number of vectors.
     */
    Mono<float[]> of(final @Nullable String tenant, final String query) {

        return cache.vector(model, tenant, query, () -> embed(query));
    }

    private Mono<float[]> embed(final String query) {

        return ReactorFlow.toMono(embeddings.embedAll(model, List.of(query))).map(response -> {

            if (response.value().size() != QUERY_COUNT) {

                throw new AiClientException("The embedding model '%s' returned %d vectors for one query"
                    .formatted(model, response.value().size()));
            }
            return response.value().getFirst();
        });
    }
}
