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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Keeps the team memos searchable by meaning, one tenant at a time.
 *
 * <p>
 * The collection is tenant-scoped: the indexer sweeps it once per tenant the {@link MemoTenants} directory lists,
 * with that tenant bound, and stores every vector under the tenant of its memo. Every statement here names the bound
 * tenant ({@link CallerTenant}), so a sweep or a batch of one tenant never reads another tenant's memos, and the
 * semantic search over {@link MemoSearch} never ranks them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class MemoEmbeddings implements EmbeddingSource<MemoEmbeddings.MemoText> {

    /** The collection name, the run-now path segment. */
    public static final String NAME = "memos";

    /** The identifier column. */
    private static final String ID = "id";

    /** The version column. */
    private static final String VERSION = "version";

    /** The bind name of the tenant. */
    private static final String TENANT = "tenant";

    /** The bind name of the requested identifiers. */
    private static final String IDS = "ids";

    /** The texts per embedding request. */
    private static final int BATCH = 20;

    /** The tenant's memos, one page after an identifier. */
    private static final String VERSIONS_SQL
        = """
          SELECT id::text AS id, md5(text) AS version FROM memo
           WHERE tenant = :tenant AND text <> '' AND id::text > :after ORDER BY id::text LIMIT :limit""";

    /** The tenant's memos among some identifiers. */
    private static final String ROWS_SQL
        = "SELECT id::text AS id, md5(text) AS version, text FROM memo WHERE tenant = :tenant AND id::text IN (:ids)";

    /** The identifiers among some that are still memos of the tenant. */
    private static final String EXISTING_SQL
        = "SELECT id::text AS id FROM memo WHERE tenant = :tenant AND text <> '' AND id::text IN (:ids)";

    /** The reactive client. */
    private final DatabaseClient client;

    /**
     * Creates the source.
     *
     * @param databaseClient the reactive client.
     */
    public MemoEmbeddings(final DatabaseClient databaseClient) {

        this.client = databaseClient;
    }

    @Override
    public EmbeddingDefinition definition() {

        return EmbeddingDefinition.of(NAME, 1).withBatchSize(BATCH).withTenantScope();
    }

    @Override
    public Flow.Publisher<RowVersion> versions(final @Nullable String after, final int limit) {

        return ReactorFlow.toFlow(CallerTenant.current()
            .flatMapMany(tenant -> client.sql(VERSIONS_SQL)
                .bind(TENANT, tenant)
                .bind("after", Objects.requireNonNullElse(after, ""))
                .bind("limit", limit)
                .map(row -> new RowVersion(Objects.requireNonNull(row.get(ID, String.class)),
                    Objects.requireNonNull(row.get(VERSION, String.class))))
                .all()));
    }

    @Override
    public Flow.Publisher<MemoText> rows(final List<String> ids) {

        return ReactorFlow.toFlow(CallerTenant.current()
            .flatMapMany(tenant -> client.sql(ROWS_SQL)
                .bind(TENANT, tenant)
                .bind(IDS, ids)
                .map(row -> new MemoText(Objects.requireNonNull(row.get(ID, String.class)),
                    Objects.requireNonNull(row.get(VERSION, String.class)),
                    Objects.requireNonNull(row.get("text", String.class))))
                .all()));
    }

    @Override
    public Flow.Publisher<String> existing(final List<String> ids) {

        return ReactorFlow.toFlow(CallerTenant.current()
            .flatMapMany(tenant -> client.sql(EXISTING_SQL)
                .bind(TENANT, tenant)
                .bind(IDS, ids)
                .map(row -> Objects.requireNonNull(row.get(ID, String.class)))
                .all()));
    }

    @Override
    public String idOf(final MemoText row) {

        return row.id();
    }

    @Override
    public String versionOf(final MemoText row) {

        return row.version();
    }

    @Override
    public String text(final MemoText row) {

        return row.text();
    }

    @Override
    public Map<String, String> metadata(final MemoText row) {

        return Map.of();
    }

    /**
     * What a memo's vector is made from.
     *
     * @param id      the memo's identifier.
     * @param version the MD5 of its text.
     * @param text    its text.
     */
    public record MemoText(String id, String version, String text) {}
}
