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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiJobFailures;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Embeds one batch: reads the rows when the job runs, keeps those whose vector is still not current, and stores their
 * texts through the vector store in one embedding request.
 *
 * <p>
 * Re-reading the rows and their stored versions at run time is what makes a job safe to run twice, late, or after a
 * restart: a row embedded meanwhile is skipped, a row changed meanwhile is embedded with its newest text, and a row
 * deleted meanwhile is not embedded. Texts and vectors are never logged.
 * </p>
 */
final class BatchEmbedder {

    /** The outcome counted for stored rows. */
    static final String EMBEDDED = "embedded";

    /** The outcome counted for rows left pending because no model is available. */
    static final String UNAVAILABLE = "unavailable";

    /** The outcome counted for rows of a batch left pending because their collection is switched off. */
    static final String PAUSED = "paused";

    /** Reports a batch left for later. */
    private static final Logger LOG = LoggerFactory.getLogger(BatchEmbedder.class);

    /** Stores the vectors, embedding the texts through the governed port. */
    private final ReactiveVectorStorePort vectors;

    /** Reads what the stored vectors were made from. */
    private final ReactiveVectorCatalogPort catalog;

    /** Stamps the stored vectors and turns a retry hint into an instant. */
    private final Clock clock;

    /** Counts the outcomes. */
    private final EmbeddingIndexObserver observer;

    /**
     * Creates the embedder.
     *
     * @param vectorStore   the vector store.
     * @param vectorCatalog the catalog of the vector store.
     * @param timeSource    the clock.
     * @param recorder      the observer.
     */
    BatchEmbedder(
        final ReactiveVectorStorePort vectorStore, final ReactiveVectorCatalogPort vectorCatalog,
        final Clock timeSource, final EmbeddingIndexObserver recorder) {

        this.vectors = vectorStore;
        this.catalog = vectorCatalog;
        this.clock = timeSource;
        this.observer = recorder;
    }

    /**
     * Runs a batch job of a collection.
     *
     * @param  source the collection the job's key names, {@code null} when no source has that name.
     * @param  job    the batch job, run under the tenant it was queued under.
     * @return        a publisher completing when the batch is handled, or failing so the job is retried.
     */
    Mono<Void> run(final @Nullable EmbeddingSource<?> source, final Job job) {

        if (source == null) {

            return Mono.error(new NonRetryableJobException("No embedding source is declared for this batch."));
        }

        final String tenant = IndexTenant.of(source.definition(), job).orElse(null);
        final IndexBatch batch = IndexBatch.decode(job.payload(), source.definition().batchSize());

        if (batch.textVersion() != source.definition().textVersion() || switchedOff(source, batch)) {

            return Mono.empty();
        }
        return embed(source, batch, tenant);
    }

    private boolean switchedOff(final EmbeddingSource<?> source, final IndexBatch batch) {

        if (source.enabled()) {

            return false;
        }
        observer.rows(source.definition().name(), PAUSED, batch.ids().size());
        return true;
    }

    /**
     * Embeds the rows of a batch whose vector is not current, or all of them for a forced batch.
     *
     * @param  <I>    the row type.
     * @param  source the collection.
     * @param  batch  the batch; a forced one embeds its rows whatever their stored vector says.
     * @param  tenant the tenant the rows belong to, {@code null} for a collection that is not tenant-scoped.
     * @return        a publisher completing when the batch is handled, or failing so the job is retried.
     */
    <I> Mono<Void> embed(final EmbeddingSource<I> source, final IndexBatch batch, final @Nullable String tenant) {

        final List<String> ids = batch.ids();
        final Set<String> asked = new LinkedHashSet<>(ids);

        return ReactorFlow.toFlux(source.rows(ids))
            .filter(row -> asked.contains(source.idOf(row)))
            .take(asked.size())
            .collectList()
            .flatMap(rows -> {

                if (rows.isEmpty()) {

                    return Mono.empty();
                }

                if (batch.forced()) {

                    return store(source, rows, Map.of(), tenant);
                }
                return ReactorFlow.toMono(catalog.metadata(tenant, rows.stream().map(source::idOf).toList()))
                    .flatMap(stored -> store(source, rows, stored, tenant));
            });
    }

    private <I> Mono<Void> store(
        final EmbeddingSource<I> source, final List<I> rows, final Map<String, Map<String, Object>> stored,
        final @Nullable String tenant) {

        final EmbeddingDefinition definition = source.definition();
        final List<VectorDocument> documents
            = IndexedDocuments.of(source, rows, stored, clock.instant().toString(), tenant);

        if (documents.isEmpty()) {

            return Mono.empty();
        }
        return ReactorFlow.toMono(vectors.add(documents))
            .doOnSuccess(done -> observer.rows(definition.name(), EMBEDDED, documents.size()))
            .onErrorMap(QuotaExhausted.class, refused -> AiJobFailures.of(refused, "The embedding quota is spent."))
            .onErrorMap(AiClientException.class, client -> AiJobFailures.of(client, clock))
            .onErrorResume(AiUnavailable.class, unavailable -> {

                observer.rows(definition.name(), UNAVAILABLE, documents.size());

                if (LOG.isWarnEnabled()) {

                    LOG.warn("No embedding model is available: {} rows of {} stay pending.", documents.size(),
                        definition.name());
                }
                return Mono.empty();
            });
    }
}
