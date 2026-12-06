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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Keeps the flag overrides in a relational table over {@link DatabaseClient}.
 *
 * <p>
 * The same table and upsert as {@link JdbcFlagStore}, so a blocking and a
 * reactive instance can share one database.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcFlagStore store = new R2dbcFlagStore(DatabaseClient.create(connectionFactory));
 *
 * Flow.Publisher<Void> done = store.set(new FlagOverride("ai-tagging", false));
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcFlagStore
 * @since  0.9.0
 */
public final class R2dbcFlagStore implements ReactiveFlagStore {

    /** Runs the statements. */
    private final DatabaseClient databaseClient;

    /**
     * Creates the store.
     *
     * @param client runs the statements.
     */
    public R2dbcFlagStore(final DatabaseClient client) {

        this.databaseClient = Objects.requireNonNull(client, "client");
    }

    /**
     * Creates the override table when it is missing.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> created = store.createTable();
     * }
     *
     * @return a publisher completing once the table exists.
     */
    public Flow.Publisher<Void> createTable() {

        return ReactorFlow.toFlow(databaseClient.sql(FlagStoreSql.CREATE_TABLE).then());
    }

    @Override
    public Flow.Publisher<Map<String, Boolean>> overrides() {

        final Mono<Map<String, Boolean>> overrides = databaseClient.sql(FlagStoreSql.SELECT_ALL)
            .map(row -> Map.entry(String.valueOf(row.get(FlagStoreSql.NAME, String.class)),
                Boolean.TRUE.equals(row.get(FlagStoreSql.ENABLED, Boolean.class))))
            .all()
            .collectMap(Map.Entry::getKey, Map.Entry::getValue)
            .map(Map::copyOf);
        return ReactorFlow.toFlow(overrides);
    }

    @Override
    public Flow.Publisher<Void> set(final FlagOverride override) {

        return ReactorFlow.toFlow(databaseClient.sql(FlagStoreSql.UPSERT)
            .bind(FlagStoreSql.NAME, override.name())
            .bind(FlagStoreSql.ENABLED, override.enabled())
            .then());
    }

    @Override
    public Flow.Publisher<Void> clear(final String name) {

        return ReactorFlow.toFlow(databaseClient.sql(FlagStoreSql.DELETE).bind(FlagStoreSql.NAME, name).then());
    }
}
