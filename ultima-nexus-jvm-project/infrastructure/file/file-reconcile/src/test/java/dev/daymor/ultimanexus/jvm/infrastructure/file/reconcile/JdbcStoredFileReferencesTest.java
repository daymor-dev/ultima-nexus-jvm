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

import org.junit.jupiter.api.BeforeEach;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * {@link JdbcStoredFileReferences} against an in-memory H2 database.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The tests are inherited from the abstract base, which PMD cannot see.
@SuppressWarnings("PMD.TestClassWithoutTestCases")
class JdbcStoredFileReferencesTest extends AbstractStoredFileReferencesTest {

    /** The client over the in-memory database. */
    private JdbcClient jdbc;

    @BeforeEach
    void setUp() {

        jdbc = JdbcClient.create(new DriverManagerDataSource(
            "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;MODE=PostgreSQL", "sa", ""));
        jdbc.sql("CREATE TABLE owned_file (id UUID PRIMARY KEY, owner_id UUID, storage_key VARCHAR(500))").update();
        jdbc.sql("CREATE TABLE ledger_blob (content_hash VARCHAR(64) PRIMARY KEY, storage_key VARCHAR(500))").update();
    }

    @Override
    StoredFileReferences reader() {

        return new JdbcStoredFileReferences(jdbc);
    }

    @Override
    void insertOwned(final UUID id, final UUID owner, final String key) {

        jdbc.sql("INSERT INTO owned_file (id, owner_id, storage_key) VALUES (?, ?, ?)").params(id, owner, key).update();
    }

    @Override
    void insertLedger(final String hash, final String key) {

        jdbc.sql("INSERT INTO ledger_blob (content_hash, storage_key) VALUES (?, ?)").params(hash, key).update();
    }
}
