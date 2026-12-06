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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test on a real PostgreSQL database: the schema script is idempotent and takes a database
 * that already holds a {@code local_account} table of another shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountSchemaIT extends StoreItSupport {

    /** The tables the script creates. */
    private static final int TABLES = 8;

    @Test
    void shouldTakeTheScriptAgainAsNoOp() {

        final JdbcTemplate template = StoreDatabase.template();

        template.execute(AccountStoreSchema.script());
        template.execute(AccountStoreSchema.script());

        assertThat(template.queryForObject("SELECT count(*) FROM information_schema.tables "
            + "WHERE table_schema = 'public' AND (table_name LIKE 'account\\_%' OR table_name LIKE 'local\\_account%')",
            Integer.class)).isEqualTo(TABLES);
    }

    @Test
    void shouldTakeDatabaseThatAlreadyHoldsSampleShapedAccountTable() {

        final JdbcTemplate template = StoreDatabase.template();
        StoreDatabase.drop();
        template.execute("CREATE TABLE local_account (id UUID PRIMARY KEY, username VARCHAR(64) NOT NULL, "
            + "email VARCHAR(254), status VARCHAR(16) NOT NULL, password_hash VARCHAR(200), roles TEXT[], "
            + "created_at TIMESTAMP WITH TIME ZONE, email_verified_at TIMESTAMP WITH TIME ZONE, password_set BOOLEAN)");
        template.update(
            "INSERT INTO local_account (id, username, status, password_hash, roles, created_at, "
                + "password_set) VALUES (?, 'legacy', 'ACTIVE', '{argon2}x', ARRAY['USER'], now(), true)",
            UUID.randomUUID());

        template.execute(AccountStoreSchema.script());
        template.execute(AccountStoreSchema.script());

        assertThat(
            template.queryForObject("SELECT count(*) FROM local_account WHERE username = 'legacy'", Integer.class))
            .isEqualTo(1);
        assertThat(template.queryForObject("SELECT count(*) FROM account_refresh_token", Integer.class)).isZero();
    }
}
