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

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagStore;

/**
 * Keeps the flag overrides in a relational table over {@link JdbcClient}.
 *
 * <p>
 * The write is one upsert, so two instances switching the same flag at once
 * leave the later write standing instead of failing on the key.
 * </p>
 *
 * {@snippet :
 *
 * JdbcFlagStore store = new JdbcFlagStore(JdbcClient.create(dataSource));
 * store.createTable();
 * store.set(new FlagOverride("ai-tagging", false));
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcFlagStore
 * @since  0.9.0
 */
public final class JdbcFlagStore implements FlagStore {

    /** Runs the statements. */
    private final JdbcClient jdbcClient;

    /**
     * Creates the store.
     *
     * @param client runs the statements.
     */
    public JdbcFlagStore(final JdbcClient client) {

        this.jdbcClient = Objects.requireNonNull(client, "client");
    }

    /**
     * Creates the override table when it is missing.
     *
     * {@snippet :
     *
     * store.createTable();
     * }
     */
    public void createTable() {

        jdbcClient.sql(FlagStoreSql.CREATE_TABLE).update();
    }

    @Override
    public Map<String, Boolean> overrides() {

        final Map<String, Boolean> overrides = new HashMap<>();
        jdbcClient.sql(FlagStoreSql.SELECT_ALL)
            .query((row, index) -> Map.entry(row.getString(FlagStoreSql.NAME), row.getBoolean(FlagStoreSql.ENABLED)))
            .list()
            .forEach(entry -> overrides.put(entry.getKey(), entry.getValue()));
        return Map.copyOf(overrides);
    }

    @Override
    public void set(final FlagOverride override) {

        jdbcClient.sql(FlagStoreSql.UPSERT)
            .param(FlagStoreSql.NAME, override.name())
            .param(FlagStoreSql.ENABLED, override.enabled())
            .update();
    }

    @Override
    public void clear(final String name) {

        jdbcClient.sql(FlagStoreSql.DELETE).param(FlagStoreSql.NAME, name).update();
    }
}
