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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.util.UUID;

import io.r2dbc.h2.H2ConnectionConfiguration;
import io.r2dbc.h2.H2ConnectionFactory;
import io.r2dbc.h2.H2ConnectionOption;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.r2dbc.core.DatabaseClient;

/**
 * {@link R2dbcStoredFileReferences} against an in-memory H2 database.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The tests are inherited from the abstract base, which PMD cannot see.
@SuppressWarnings("PMD.TestClassWithoutTestCases")
class R2dbcStoredFileReferencesTest extends AbstractStoredFileReferencesTest {

    /** The client over the in-memory database. */
    private DatabaseClient client;

    @BeforeEach
    void setUp() {

        client = DatabaseClient.create(new H2ConnectionFactory(H2ConnectionConfiguration.builder()
            .inMemory(UUID.randomUUID().toString())
            .username("sa")
            .password("")
            .property(H2ConnectionOption.DB_CLOSE_DELAY, "-1")
            .build()));
        client.sql("CREATE TABLE owned_file (id UUID PRIMARY KEY, owner_id UUID, storage_key VARCHAR(500))")
            .fetch()
            .rowsUpdated()
            .block();
        client.sql("CREATE TABLE ledger_blob (content_hash VARCHAR(64) PRIMARY KEY, storage_key VARCHAR(500))")
            .fetch()
            .rowsUpdated()
            .block();
    }

    @Override
    StoredFileReferences reader() {

        return new R2dbcStoredFileReferences(client);
    }

    @Override
    void insertOwned(final UUID id, final UUID owner, final String key) {

        DatabaseClient.GenericExecuteSpec statement
            = client.sql("INSERT INTO owned_file (id, owner_id, storage_key) VALUES (:id, :owner, :key)")
                .bind("id", id)
                .bind("owner", owner);

        if (key == null) {

            statement = statement.bindNull("key", String.class);
        } else {

            statement = statement.bind("key", key);
        }
        statement.fetch().rowsUpdated().block();
    }

    @Override
    void insertLedger(final String hash, final String key) {

        client.sql("INSERT INTO ledger_blob (content_hash, storage_key) VALUES (:hash, :key)")
            .bind("hash", hash)
            .bind("key", key)
            .fetch()
            .rowsUpdated()
            .block();
    }
}
