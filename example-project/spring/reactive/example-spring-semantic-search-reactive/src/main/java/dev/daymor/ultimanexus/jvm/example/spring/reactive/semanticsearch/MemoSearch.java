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

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch.SemanticCollection;

/**
 * The team memos collection of the semantic search: {@code GET /api/memos/semantic-search}.
 *
 * <p>
 * Every memo of a tenant is visible to everyone signed in to that tenant, so {@link #scope} adds no condition. The
 * collection is {@linkplain #tenantScoped() tenant-scoped}: the endpoint ranks, counts and caches inside the tenant of
 * the caller's token only, so a caller of another tenant sees neither the memos nor their scores nor whether any
 * exist. {@link #visible} loads the ranked memos with the tenant named in the SQL as a second layer.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class MemoSearch implements SemanticCollection<MemoView> {

    /** The tenant's memos among some identifiers. */
    private static final String VISIBLE_SQL
        = "SELECT id::text AS id, text FROM memo WHERE tenant = :tenant AND id::text IN (:ids)";

    /** The reactive client. */
    private final DatabaseClient client;

    /**
     * Creates the collection.
     *
     * @param databaseClient the reactive client.
     */
    public MemoSearch(final DatabaseClient databaseClient) {

        this.client = databaseClient;
    }

    @Override
    public String name() {

        return MemoEmbeddings.NAME;
    }

    @Override
    public boolean tenantScoped() {

        return true;
    }

    @Override
    public Mono<MetadataFilter> scope(final @Nullable Principal caller) {

        return Mono.justOrEmpty(caller).map(who -> MetadataFilter.none());
    }

    @Override
    public Mono<Map<String, MemoView>> visible(final List<String> ids, final @Nullable Principal caller) {

        return CallerTenant.current()
            .flatMapMany(tenant -> client.sql(VISIBLE_SQL)
                .bind("tenant", tenant)
                .bind("ids", ids)
                .map(row -> new MemoView(Objects.requireNonNull(row.get("id", String.class)),
                    Objects.requireNonNull(row.get("text", String.class))))
                .all())
            .collectMap(MemoView::id, memo -> memo);
    }
}
