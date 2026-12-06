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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;

import io.r2dbc.spi.ConnectionFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.DatabaseClient.GenericExecuteSpec;
import org.springframework.r2dbc.core.binding.BindMarkersFactory;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorCodec;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSql;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * {@link ReactiveVectorCatalogPort} listing and counting the rows of a
 * pgvector table of one embedding model over R2DBC, optionally by metadata.
 *
 * <p>
 * It reads the same table as {@link R2dbcPgVectorStore}; a database failure
 * signals an {@link AiClientException}.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveVectorCatalogPort catalog = new R2dbcPgVectorCatalog(connectionFactory, settings);
 *
 * Flow.Publisher<Long> total = catalog.count(MetadataFilter.none());
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcPgVectorStore
 * @since  0.9.0
 */
public final class R2dbcPgVectorCatalog implements ReactiveVectorCatalogPort {

    /** Runs the statements, with PostgreSQL's {@code $n} bind markers. */
    private final DatabaseClient client;

    /** The statements. */
    private final PgVectorSql sql;

    /** Reads the metadata. */
    private final PgVectorCodec codec;

    /** The model whose rows are read. */
    private final String model;

    /**
     * Creates a catalog over a connection factory.
     *
     * @param connectionFactory the PostgreSQL connection factory.
     * @param settings          the table shape and the embedding model.
     */
    public R2dbcPgVectorCatalog(final ConnectionFactory connectionFactory, final PgVectorSettings settings) {

        this.client = DatabaseClient.builder()
            .connectionFactory(connectionFactory)
            .bindMarkers(BindMarkersFactory.indexed("$", 1))
            .build();
        this.sql = new PgVectorSql(Objects.requireNonNull(settings, "settings"));
        this.codec = new PgVectorCodec(settings);
        this.model = settings.model();
    }

    @Override
    public Flow.Publisher<List<String>> ids(final MetadataFilter filter) {

        final Mono<List<String>> ids = Mono.defer(
            () -> bind(sql.listIds(filter)).map(row -> Objects.requireNonNull(row.get(PgVectorSql.ID, String.class)))
                .all()
                .collectList())
            .onErrorMap(R2dbcPgVectorCatalog::translate);
        return ReactorFlow.toFlow(ids);
    }

    @Override
    public
        Flow.Publisher<List<String>> ids(final MetadataFilter filter, final @Nullable String after, final int limit) {

        final Mono<List<String>> ids = Mono.defer(() -> bind(sql.listIds(filter, after, limit))
            .map(row -> Objects.requireNonNull(row.get(PgVectorSql.ID, String.class)))
            .all()
            .collectList()).onErrorMap(R2dbcPgVectorCatalog::translate);
        return ReactorFlow.toFlow(ids);
    }

    @Override
    public Flow.Publisher<Map<String, Map<String, Object>>> metadata(
        final @Nullable String tenant, final List<String> ids) {

        final Mono<Map<String, Map<String, Object>>> stored = Mono.defer(() -> {

            final String statement = sql.metadataOf(ids);

            if (ids.isEmpty()) {

                return Mono.just(Map.<String, Map<String, Object>>of());
            }
            return client.sql(statement)
                .bind(PgVectorSql.MODEL, model)
                .bind(PgVectorSql.TENANT, PgVectorSql.tenantValue(tenant))
                .bind(PgVectorSql.IDS, ids)
                .map(row -> Map.entry(Objects.requireNonNull(row.get(PgVectorSql.ID, String.class)),
                    codec.metadataOf(row.get(PgVectorSql.METADATA, String.class))))
                .all()
                .collect(LinkedHashMap<String, Map<String, Object>>::new,
                    (byId, entry) -> byId.put(entry.getKey(), entry.getValue()))
                .map(Collections::unmodifiableMap);
        }).onErrorMap(R2dbcPgVectorCatalog::translate);
        return ReactorFlow.toFlow(stored);
    }

    @Override
    public Flow.Publisher<Long> count(final MetadataFilter filter) {

        final Mono<Long> count
            = Mono.defer(() -> bind(sql.count(filter)).map(row -> Objects.requireNonNull(row.get(0, Long.class))).one())
                .onErrorMap(R2dbcPgVectorCatalog::translate);
        return ReactorFlow.toFlow(count);
    }

    private GenericExecuteSpec bind(final PgVectorSql.Query query) {

        GenericExecuteSpec spec = client.sql(query.sql());

        for (final Map.Entry<String, Object> parameter: query.parameters().entrySet()) {

            spec = spec.bind(parameter.getKey(), parameter.getValue());
        }
        return spec;
    }

    private static Throwable translate(final Throwable failure) {

        if (failure instanceof AiClientException
            || failure instanceof QuotaExhausted
            || failure instanceof AiUnavailable
            || failure instanceof IllegalArgumentException) {

            return failure;
        }
        return new AiClientException("pgvector store call failed", failure);
    }
}
