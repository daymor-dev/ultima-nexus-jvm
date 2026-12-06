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

import java.security.Principal;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorSearchPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Searches a {@link SemanticCollection} by meaning: the query text becomes a vector (through the governed embedding
 * port, cached), the vector is ranked inside the caller's scope, and the ranked items are loaded through the
 * collection's own scoped lookup.
 *
 * <p>
 * Refusals are answers, not failures. An unavailable AI, a spent quota, an index with nothing in the caller's scope
 * and a collection switched off each produce a typed {@link SemanticSearchResult}: the collection's keyword fallback
 * when it has one, otherwise {@link SemanticSearchResult#UNAVAILABLE}. A bad query ({@link QueryRejectedException})
 * and a refused caller ({@link SemanticAccessDeniedException}) are errors, signalled before anything is embedded.
 * The query text is never logged.
 * </p>
 *
 * <p>
 * Every search runs inside one tenant's documents or inside the shared ones, never across tenants. For a
 * {@linkplain SemanticCollection#tenantScoped() tenant-scoped} collection the tenant is the one the request is bound
 * to (the reactive pipeline's tenant, else the tenant bound to the calling thread), whatever the collection's scope
 * names; a request bound to none is refused with {@code TenantRequiredException} before anything is embedded. Any
 * other collection is ranked and counted among the shared documents only. The query vector is cached per tenant.
 * </p>
 *
 * {@snippet :
 *
 * Mono<SemanticSearchResult<NoteView>> found = service.search(notes, principal, "sad songs", 10);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SemanticSearchService {

    /** The vectors of queries, cached per tenant. */
    private final QueryVectors queries;

    /** Ranks a vector. */
    private final ReactiveVectorSearchPort ranking;

    /** Counts what is embedded. */
    private final ReactiveVectorCatalogPort catalog;

    /** The model, bounds and similarity floor. */
    private final SemanticSearchSettings settings;

    /** Reads the tenant the request is bound to. */
    private final BoundTenant bound;

    /**
     * Creates the service.
     *
     * @param embeddings the governed embedding port.
     * @param search     ranks a vector inside a metadata filter.
     * @param catalog    counts the documents in a scope.
     * @param cache      remembers query vectors.
     * @param settings   the model, bounds and similarity floor.
     */
    public SemanticSearchService(
        final ReactiveEmbeddingPort embeddings, final ReactiveVectorSearchPort search,
        final ReactiveVectorCatalogPort catalog, final QueryVectorCache cache, final SemanticSearchSettings settings) {

        this(embeddings, search, catalog, cache, settings, new BoundTenant(null));
    }

    /**
     * Creates the service reading the tenant a request is bound to through a tenant runtime.
     *
     * @param embeddings the governed embedding port.
     * @param search     ranks a vector inside a metadata filter.
     * @param catalog    counts the documents in a scope.
     * @param cache      remembers query vectors.
     * @param settings   the model, bounds and similarity floor.
     * @param bound      reads the tenant the request is bound to.
     */
    SemanticSearchService(
        final ReactiveEmbeddingPort embeddings, final ReactiveVectorSearchPort search,
        final ReactiveVectorCatalogPort catalog, final QueryVectorCache cache, final SemanticSearchSettings settings,
        final BoundTenant bound) {

        this.queries = new QueryVectors(cache, embeddings, settings.model());
        this.ranking = search;
        this.catalog = catalog;
        this.settings = settings;
        this.bound = bound;
    }

    /**
     * Searches a collection.
     *
     * @param  <T>        the item type.
     * @param  collection the collection.
     * @param  caller     the authenticated caller, {@code null} when there is none.
     * @param  rawQuery   the query as typed.
     * @param  rawLimit   how many items at most, {@code null} for the default; clamped to {@code [1, maxLimit]}.
     * @return            the typed answer, or an error for a rejected query, a refused caller or a tenant-scoped
     *                    collection searched with no tenant bound ({@code TenantRequiredException}).
     */
    public <T> Mono<SemanticSearchResult<T>> search(
        final SemanticCollection<T> collection, final @Nullable Principal caller, final String rawQuery,
        final @Nullable Integer rawLimit) {

        return Mono.deferContextual(context -> {

            final Asked asked
                = Asked.of(settings, rawQuery, rawLimit, bound.of(context).orElse(null), collection.tenantScoped());
            return search(collection, caller, asked);
        });
    }

    private <T> Mono<SemanticSearchResult<T>> search(
        final SemanticCollection<T> collection, final @Nullable Principal caller, final Asked asked) {

        if (!collection.enabled()) {

            return asked.fallback(collection, caller, SemanticSearchResult.SWITCHED_OFF, null);
        }
        return collection.scope(caller)
            .switchIfEmpty(Mono.error(() -> new SemanticAccessDeniedException(caller != null)))
            .flatMap(filter -> ranked(collection, caller, asked, filter.withTenant(asked.rowTenant())));
    }

    private <T> Mono<SemanticSearchResult<T>> ranked(
        final SemanticCollection<T> collection, final @Nullable Principal caller, final Asked asked,
        final MetadataFilter filter) {

        return queries.of(asked.tenant(), asked.query())
            .flatMap(vector -> ReactorFlow
                .toMono(ranking.searchByVector(vector, asked.limit(), settings.similarityThreshold(), filter)))
            .flatMap(documents -> {

                if (documents.isEmpty()) {

                    return empty(collection, caller, asked, filter);
                }
                return RankedItems.load(collection, caller, documents);
            })
            .onErrorResume(QuotaExhausted.class,
                refused -> asked.fallback(collection, caller, SemanticSearchResult.AI_QUOTA_EXHAUSTED,
                    refused.resumeAt()))
            .onErrorResume(AiUnavailable.class,
                refused -> asked.fallback(collection, caller, SemanticSearchResult.AI_UNAVAILABLE, null))
            .onErrorResume(AiClientException.class, failure -> asked.fallback(collection, caller, failure.failureCode(),
                failure.retryAfter().map(wait -> Instant.now().plus(wait)).orElse(null)));
    }

    private <T> Mono<SemanticSearchResult<T>> empty(
        final SemanticCollection<T> collection, final @Nullable Principal caller, final Asked asked,
        final MetadataFilter filter) {

        return ReactorFlow.toMono(catalog.count(filter)).flatMap(count -> {

            if (count == 0) {

                return asked.fallback(collection, caller, SemanticSearchResult.NOTHING_EMBEDDED, null);
            }
            return Mono.just(SemanticSearchResult.<T>semantic(List.of()));
        });
    }
}
