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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;

/**
 * Reads one account with its roles over JDBC.
 *
 * {@snippet :
 *
 * Account account = new JdbcAccountReads(client).find(AccountSql.ACCOUNT_BY_ID, AccountSql.ID, id);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JdbcAccountReads {

    /** Runs the statements. */
    private final JdbcClient client;

    JdbcAccountReads(final JdbcClient client) {

        this.client = client;
    }

    @Nullable
    Account find(final String sql, final String bind, final Object value) {

        return client.sql(sql).param(bind, value).query((rs, index) -> row(rs)).optional().map(row -> {

            final Set<String> roles = new HashSet<>(
                client.sql(AccountSql.ROLES_OF).param(AccountSql.ID, row.id()).query(String.class).list());

            return row.withRoles(roles);
        }).orElse(null);
    }

    private static AccountRow row(final ResultSet rs) throws SQLException {

        return new AccountRow(rs.getObject(AccountSql.ID, UUID.class), rs.getString(AccountSql.USERNAME),
            rs.getString(AccountSql.EMAIL), AccountStatus.valueOf(rs.getString(AccountSql.STATUS)),
            rs.getString(AccountSql.PASSWORD_HASH),
            AccountRow.instant(rs.getObject(AccountSql.VERIFIED_AT, OffsetDateTime.class)));
    }
}
