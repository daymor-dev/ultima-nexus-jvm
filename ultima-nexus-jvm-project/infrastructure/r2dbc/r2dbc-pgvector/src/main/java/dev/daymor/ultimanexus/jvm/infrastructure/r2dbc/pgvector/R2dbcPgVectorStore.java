/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import io.r2dbc.spi.ConnectionFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.binding.BindMarkersFactory;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddedDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactivePrecomputedVectorPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorSearchPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorCodec;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSql;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * {@link ReactiveVectorStorePort} keeping embeddings in a PostgreSQL pgvector
 * table over R2DBC, without blocking.
 *
 * <p>
 * Documents are embedded through the {@link ReactiveEmbeddingPort} with the
 * store's model, upserted in one transaction (joining the caller's when one is
 * active), and searched by distance within that model only. A vector whose
 * length differs from the table's dimension, or a failure of the database,
 * signals an {@link AiClientException}.
 * A {@code QuotaExhausted} or {@code AiUnavailable} refusal of the embedder
 * passes through unchanged. The store also stores documents with precomputed
 * vectors; {@link R2dbcPgVectorCatalog} lists and counts them.
 * </p>
 *
 * <p>
 * Every statement is confined to one tenant: a document is stored under its
 * own tenant, and a search or a delete reaches only the documents of the
 * tenant its filter or argument names, or the shared documents when it names
 * none.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveVectorStorePort store = new R2dbcPgVectorStore(connectionFactory, settings, embeddings);
 *
 * Flow.Publisher<List<VectorDocument>> hits = store.search(VectorQuery.of("billing question", 5));
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcPgVectorSchemaInitializer
 * @since  0.9.0
 */
public final class R2dbcPgVectorStore
    implements ReactiveVectorStorePort, ReactiveVectorSearchPort, ReactivePrecomputedVectorPort {

    /** Runs the statements, with PostgreSQL's {@code $n} bind markers. */
    private final DatabaseClient client;

    /** Wraps a write in a transaction. */
    private final TransactionalOperator transactions;

    /** The table shape and the model. */
    private final PgVectorSettings settings;

    /** The statements. */
    private final PgVectorSql sql;

    /** Runs the similarity search. */
    private final R2dbcPgVectorRanker ranker;

    /** Converts vectors and metadata. */
    private final PgVectorCodec codec;

    /** Embeds the texts. */
    private final ReactiveEmbeddingPort embeddings;

    /**
     * Creates a store over a connection factory.
     *
     * @param connectionFactory the PostgreSQL connection factory.
     * @param settings          the table shape and the embedding model.
     * @param embeddings        embeds the texts, never {@code null}.
     */
    public R2dbcPgVectorStore(
        final ConnectionFactory connectionFactory, final PgVectorSettings settings,
        final ReactiveEmbeddingPort embeddings) {

        this.client = DatabaseClient.builder()
            .connectionFactory(connectionFactory)
            .bindMarkers(BindMarkersFactory.indexed("$", 1))
            .build();
        this.transactions = TransactionalOperator.create(new R2dbcTransactionManager(connectionFactory));
        this.settings = Objects.requireNonNull(settings, "settings");
        this.sql = new PgVectorSql(settings);
        this.codec = new PgVectorCodec(settings);
        this.ranker = new R2dbcPgVectorRanker(client, transactions, settings);
        this.embeddings = Objects.requireNonNull(embeddings, "embeddings");
    }

    @Override
    public Flow.Publisher<Void> add(final List<VectorDocument> documents) {

        if (documents.isEmpty()) {

            return ReactorFlow.toFlow(Mono.<Void>empty());
        }

        final Mono<Void> added
            = embed(documents.stream().map(VectorDocument::text).toList()).flatMap(vectors -> write(documents, vectors))
                .onErrorMap(R2dbcPgVectorStore::translate);
        return ReactorFlow.toFlow(added);
    }

    @Override
    public Flow.Publisher<Void> addEmbedded(final String model, final List<EmbeddedDocument> documents) {

        final Mono<Void> added = Mono.defer(() -> {

            codec.requireModel(model);

            if (documents.isEmpty()) {

                return Mono.<Void>empty();
            }
            return write(documents.stream().map(EmbeddedDocument::document).toList(),
                documents.stream().map(EmbeddedDocument::vector).toList());
        }).onErrorMap(R2dbcPgVectorStore::translate);
        return ReactorFlow.toFlow(added);
    }

    private Mono<Void> write(final List<VectorDocument> documents, final List<float[]> vectors) {

        return transactions.transactional(Flux.range(0, documents.size())
            .concatMap(index -> upsert(vectors.get(index), documents.get(index)))
            .then());
    }

    @Override
    public Flow.Publisher<List<VectorDocument>> search(final VectorQuery query) {

        final Mono<List<VectorDocument>> hits = embed(List.of(query.text()))
            .flatMap(
                vectors -> ranker.rank(vectors.getFirst(), query.topK(), query.similarityThreshold(), query.filter()))
            .onErrorMap(R2dbcPgVectorStore::translate);
        return ReactorFlow.toFlow(hits);
    }

    @Override
    public Flow.Publisher<List<VectorDocument>> searchByVector(
        final float[] vector, final int topK, final double similarityThreshold, final MetadataFilter filter) {

        final Mono<List<VectorDocument>> hits = Mono.defer(() -> ranker.rank(vector, topK, similarityThreshold, filter))
            .onErrorMap(R2dbcPgVectorStore::translate);
        return ReactorFlow.toFlow(hits);
    }

    @Override
    public Flow.Publisher<Void> delete(final @Nullable String tenant, final List<String> ids) {

        if (ids.isEmpty()) {

            return ReactorFlow.toFlow(Mono.<Void>empty());
        }

        final Mono<Void> deleted = client.sql(sql.delete())
            .bind(PgVectorSql.MODEL, settings.model())
            .bind(PgVectorSql.TENANT, PgVectorSql.tenantValue(tenant))
            .bind(PgVectorSql.IDS, ids)
            .fetch()
            .rowsUpdated()
            .then()
            .onErrorMap(R2dbcPgVectorStore::translate);
        return ReactorFlow.toFlow(deleted);
    }

    private Mono<List<float[]>> embed(final List<String> texts) {

        return ReactorFlow.toMono(embeddings.embedAll(settings.model(), texts)).map(response -> {

            if (response.value().size() != texts.size()) {

                throw new AiClientException("The embedding model '%s' returned %d vectors for %d texts"
                    .formatted(settings.model(), response.value().size(), texts.size()));
            }
            return response.value();
        });
    }

    private Mono<Void> upsert(final float[] vector, final VectorDocument document) {

        final String id;

        if (document.id() == null) {

            id = UUID.randomUUID().toString();
        } else {

            id = document.id();
        }
        return client.sql(sql.upsert())
            .bind(PgVectorSql.ID, id)
            .bind(PgVectorSql.MODEL, settings.model())
            .bind(PgVectorSql.TENANT, PgVectorSql.tenantValue(document.tenant()))
            .bind(PgVectorSql.CONTENT, document.text())
            .bind(PgVectorSql.METADATA, codec.metadataJson(document.metadata()))
            .bind(PgVectorSql.EMBEDDING, codec.vectorLiteral(vector))
            .fetch()
            .rowsUpdated()
            .then();
    }

    private static Throwable translate(final Throwable failure) {

        if (failure instanceof AiClientException
            || failure instanceof QuotaExhausted
            || failure instanceof AiUnavailable) {

            return failure;
        }
        return new AiClientException("pgvector store call failed", failure);
    }
}
