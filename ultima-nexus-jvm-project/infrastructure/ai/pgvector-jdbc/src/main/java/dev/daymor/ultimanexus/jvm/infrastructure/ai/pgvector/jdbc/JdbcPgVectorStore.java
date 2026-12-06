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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddedDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.PrecomputedVectorPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorSearchPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorCodec;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSql;

/**
 * {@link VectorStorePort} keeping embeddings in a PostgreSQL pgvector table
 * through a {@link DataSource}.
 *
 * <p>
 * Documents are embedded through the {@link EmbeddingPort} with the store's
 * model, upserted as one batch in one transaction (joining the caller's when
 * one is active) and searched by distance within that model only. A vector
 * whose length differs from the table's dimension, or a failure of the
 * database, throws an {@link AiClientException}.
 * A {@code QuotaExhausted} or {@code AiUnavailable} refusal of the embedder
 * passes through unchanged. The store also lists and counts documents by
 * metadata and stores documents with precomputed vectors.
 * </p>
 *
 * <p>
 * Every statement is confined to one tenant: a document is stored under its
 * own tenant, and every search, listing, count, read and delete reaches only
 * the documents of the tenant its filter or argument names, or the shared
 * documents when it names none.
 * </p>
 *
 * {@snippet :
 *
 * VectorStorePort store = new JdbcPgVectorStore(dataSource, settings, embeddingPort);
 *
 * List<VectorDocument> hits = store.search(VectorQuery.of("billing question", 5));
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcPgVectorSchemaInitializer
 * @since  0.9.0
 */
public final class JdbcPgVectorStore
    implements VectorStorePort, VectorSearchPort, VectorCatalogPort, PrecomputedVectorPort {

    /** The failure of an id listing. */
    private static final String IDS_FAILED = "pgvector store ids failed";

    /** Runs the named-parameter statements. */
    private final NamedParameterJdbcTemplate template;

    /** Wraps a write in a transaction. */
    private final TransactionTemplate transactions;

    /** The table shape and the model. */
    private final PgVectorSettings settings;

    /** The statements. */
    private final PgVectorSql sql;

    /** Converts vectors and metadata. */
    private final PgVectorCodec codec;

    /** Embeds the texts. */
    private final EmbeddingPort embeddings;

    /**
     * Creates a store over a data source.
     *
     * @param dataSource the PostgreSQL data source.
     * @param settings   the table shape and the embedding model.
     * @param embeddings embeds the texts, never {@code null}.
     */
    public JdbcPgVectorStore(
        final DataSource dataSource, final PgVectorSettings settings, final EmbeddingPort embeddings) {

        this.template = new NamedParameterJdbcTemplate(dataSource);
        this.transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        this.settings = Objects.requireNonNull(settings, "settings");
        this.sql = new PgVectorSql(settings);
        this.codec = new PgVectorCodec(settings);
        this.embeddings = Objects.requireNonNull(embeddings, "embeddings");
    }

    @Override
    public void add(final List<VectorDocument> documents) {

        if (documents.isEmpty()) {

            return;
        }

        final List<float[]> vectors = embed(documents.stream().map(VectorDocument::text).toList());
        write(documents, vectors);
    }

    @Override
    public void addEmbedded(final String model, final List<EmbeddedDocument> documents) {

        codec.requireModel(model);

        if (documents.isEmpty()) {

            return;
        }
        write(documents.stream().map(EmbeddedDocument::document).toList(),
            documents.stream().map(EmbeddedDocument::vector).toList());
    }

    @Override
    public List<String> ids(final MetadataFilter filter) {

        final PgVectorSql.Query query = sql.listIds(filter);

        try {

            return template.queryForList(query.sql(), query.parameters(), String.class);
        } catch (final DataAccessException exception) {

            throw new AiClientException(IDS_FAILED, exception);
        }
    }

    @Override
    public List<String> ids(final MetadataFilter filter, final @Nullable String after, final int limit) {

        final PgVectorSql.Query query = sql.listIds(filter, after, limit);

        try {

            return template.queryForList(query.sql(), query.parameters(), String.class);
        } catch (final DataAccessException exception) {

            throw new AiClientException(IDS_FAILED, exception);
        }
    }

    @Override
    public Map<String, Map<String, Object>> metadata(final @Nullable String tenant, final List<String> ids) {

        final String statement = sql.metadataOf(ids);

        if (ids.isEmpty()) {

            return Map.of();
        }

        final Map<String, Map<String, Object>> stored = new LinkedHashMap<>();

        try {

            template.query(statement, scoped(tenant, ids), rows -> {

                stored.put(rows.getString(PgVectorSql.ID), codec.metadataOf(rows.getString(PgVectorSql.METADATA)));
            });
        } catch (final DataAccessException exception) {

            throw new AiClientException("pgvector store metadata failed", exception);
        }
        return Collections.unmodifiableMap(stored);
    }

    @Override
    public long count(final MetadataFilter filter) {

        final PgVectorSql.Query query = sql.count(filter);

        try {

            return Objects.requireNonNull(template.queryForObject(query.sql(), query.parameters(), Long.class));
        } catch (final DataAccessException exception) {

            throw new AiClientException("pgvector store count failed", exception);
        }
    }

    private void write(final List<VectorDocument> documents, final List<float[]> vectors) {

        final MapSqlParameterSource[] batch = new MapSqlParameterSource[documents.size()];

        for (int index = 0; index < batch.length; index++) {

            batch[index] = row(vectors.get(index), documents.get(index));
        }

        try {

            transactions.executeWithoutResult(status -> template.batchUpdate(sql.upsert(), batch));
        } catch (final DataAccessException exception) {

            throw new AiClientException("pgvector store add failed", exception);
        }
    }

    @Override
    public List<VectorDocument> search(final VectorQuery query) {

        return rank(embed(List.of(query.text())).getFirst(), query.topK(), query.similarityThreshold(), query.filter());
    }

    @Override
    public List<VectorDocument> searchByVector(
        final float[] vector, final int topK, final double similarityThreshold, final MetadataFilter filter) {

        return rank(vector, topK, similarityThreshold, filter);
    }

    private List<VectorDocument> rank(
        final float[] vector, final int topK, final double similarityThreshold, final MetadataFilter filter) {

        if (topK <= 0) {

            throw new IllegalArgumentException("topK must be positive: " + topK);
        }

        final PgVectorSql.Query query = sql.search(filter);
        final MapSqlParameterSource parameters
            = new MapSqlParameterSource(query.parameters()).addValue(PgVectorSql.EMBEDDING, codec.vectorLiteral(vector))
                .addValue(PgVectorSql.TOP_K, topK)
                .addValue(PgVectorSql.THRESHOLD, similarityThreshold);

        try {

            final Optional<String> iterative = sql.iterativeScan();

            if (iterative.isEmpty()) {

                return run(query.sql(), parameters, filter);
            }
            return Objects.requireNonNull(transactions.execute(status -> {

                template.getJdbcOperations().execute(iterative.get());
                return run(query.sql(), parameters, filter);
            }));
        } catch (final DataAccessException exception) {

            throw new AiClientException("pgvector store search failed", exception);
        }
    }

    private List<VectorDocument> run(
        final String statement, final MapSqlParameterSource parameters, final MetadataFilter filter) {

        return template.query(statement, parameters,
            (rows, number) -> codec.toDocument(rows.getString(PgVectorSql.ID), rows.getString(PgVectorSql.CONTENT),
                rows.getString(PgVectorSql.METADATA), rows.getDouble("score"), filter));
    }

    @Override
    public void delete(final @Nullable String tenant, final List<String> ids) {

        if (ids.isEmpty()) {

            return;
        }

        try {

            template.update(sql.delete(), scoped(tenant, ids));
        } catch (final DataAccessException exception) {

            throw new AiClientException("pgvector store delete failed", exception);
        }
    }

    private Map<String, Object> scoped(final @Nullable String tenant, final List<String> ids) {

        return Map.of(PgVectorSql.MODEL, settings.model(), PgVectorSql.TENANT, PgVectorSql.tenantValue(tenant),
            PgVectorSql.IDS, ids);
    }

    private List<float[]> embed(final List<String> texts) {

        final List<float[]> vectors = embeddings.embedAll(settings.model(), texts).value();

        if (vectors.size() != texts.size()) {

            throw new AiClientException("The embedding model '%s' returned %d vectors for %d texts"
                .formatted(settings.model(), vectors.size(), texts.size()));
        }
        return vectors;
    }

    private MapSqlParameterSource row(final float[] vector, final VectorDocument document) {

        final String id;

        if (document.id() == null) {

            id = UUID.randomUUID().toString();
        } else {

            id = document.id();
        }
        return new MapSqlParameterSource().addValue(PgVectorSql.ID, id)
            .addValue(PgVectorSql.MODEL, settings.model())
            .addValue(PgVectorSql.TENANT, PgVectorSql.tenantValue(document.tenant()))
            .addValue(PgVectorSql.CONTENT, document.text())
            .addValue(PgVectorSql.METADATA, codec.metadataJson(document.metadata()))
            .addValue(PgVectorSql.EMBEDDING, codec.vectorLiteral(vector));
    }
}
