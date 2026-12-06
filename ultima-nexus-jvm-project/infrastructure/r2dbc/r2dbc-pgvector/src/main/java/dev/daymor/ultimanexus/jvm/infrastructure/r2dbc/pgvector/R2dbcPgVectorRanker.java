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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import io.r2dbc.spi.Readable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorCodec;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSql;

/**
 * Runs the similarity search of {@link R2dbcPgVectorStore} against a vector it
 * already holds, with the metadata filter inside the ranked selection.
 *
 * <p>
 * A filtered search on an approximate index first switches the index to
 * iterative scans for the surrounding transaction, so the filter cannot starve
 * the {@code topK} (pgvector 0.8 or later).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class R2dbcPgVectorRanker {

    /** Runs the statements. */
    private final DatabaseClient client;

    /** Wraps a filtered search in a transaction. */
    private final TransactionalOperator transactions;

    /** The statements. */
    private final PgVectorSql sql;

    /** Converts vectors and metadata. */
    private final PgVectorCodec codec;

    /**
     * Creates the ranker.
     *
     * @param client       runs the statements.
     * @param transactions wraps a filtered search in a transaction.
     * @param settings     the table shape and the model.
     */
    R2dbcPgVectorRanker(
        final DatabaseClient client, final TransactionalOperator transactions, final PgVectorSettings settings) {

        this.client = Objects.requireNonNull(client, "client");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.sql = new PgVectorSql(settings);
        this.codec = new PgVectorCodec(settings);
    }

    Mono<List<VectorDocument>>
        rank(final float[] vector, final int topK, final double similarityThreshold, final MetadataFilter filter) {

        if (topK <= 0) {

            return Mono.error(new IllegalArgumentException("topK must be positive: " + topK));
        }

        final PgVectorSql.Query query = sql.search(filter);
        final Optional<String> iterative = sql.iterativeScan();
        final String literal = codec.vectorLiteral(vector);
        final Mono<List<VectorDocument>> ranked = Mono.defer(() -> {

            DatabaseClient.GenericExecuteSpec statement = client.sql(query.sql())
                .bind(PgVectorSql.EMBEDDING, literal)
                .bind(PgVectorSql.TOP_K, topK)
                .bind(PgVectorSql.THRESHOLD, similarityThreshold);

            for (final Map.Entry<String, Object> parameter: query.parameters().entrySet()) {

                statement = statement.bind(parameter.getKey(), parameter.getValue());
            }
            return statement.map(row -> hit(row, filter)).all().collectList();
        });

        if (iterative.isEmpty()) {

            return ranked;
        }
        return transactions.transactional(client.sql(iterative.get()).fetch().rowsUpdated().then(ranked));
    }

    private VectorDocument hit(final Readable row, final MetadataFilter filter) {

        return codec.toDocument(Objects.requireNonNull(row.get(PgVectorSql.ID, String.class)),
            Objects.requireNonNull(row.get(PgVectorSql.CONTENT, String.class)),
            row.get(PgVectorSql.METADATA, String.class), Objects.requireNonNull(row.get("score", Double.class)),
            filter);
    }
}
