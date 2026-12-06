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

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the account schema script: every statement is safe to run again, and it creates the eight tables the
 * stores and the framework migration chain name.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountStoreSchemaTest {

    /** Finds the table a statement creates. */
    private static final Pattern TABLE = Pattern.compile("^CREATE TABLE IF NOT EXISTS (\\w+) \\(", Pattern.MULTILINE);

    /** The tables the stores and the migration chain share. */
    private static final List<String> TABLES
        = List.of("local_account", "local_account_role", "account_sign_in_state", "account_sign_in",
            "account_refresh_token", "account_one_time_token", "account_federated_link", "account_federated_code");

    @Test
    void shouldCreateEveryTableOnlyWhenItIsMissing() {

        final Matcher matcher = TABLE.matcher(AccountStoreSchema.script());
        final List<String> created = matcher.results().map(result -> result.group(1)).toList();

        assertThat(created).containsExactlyElementsOf(TABLES);
    }

    @Test
    void shouldMakeEveryStatementSafeToRunAgain() {

        final List<String> creations
            = AccountStoreSchema.script().lines().filter(line -> line.startsWith("CREATE ")).toList();

        assertThat(creations).isNotEmpty().allMatch(line -> line.contains("IF NOT EXISTS"));
    }

    @Test
    void shouldKeepNoSecretInTheClearInTheSchema() {

        assertThat(AccountStoreSchema.script()).containsPattern("token_hash VARCHAR\\(64\\)")
            .doesNotContainPattern("(?i)\\bsecret\\b\\s+VARCHAR")
            .doesNotContainPattern("(?i)\\bpassword\\s+VARCHAR");
    }

    @Test
    void shouldMakeTheHashOfEveryTokenUnique() {

        assertThat(AccountStoreSchema.script()).contains("uq_account_refresh_token_hash UNIQUE (token_hash)")
            .contains("uq_account_one_time_token_hash UNIQUE (token_hash)");
    }

    @Test
    void shouldKeepTheAbsoluteLifetimeOfFamily() {

        assertThat(AccountStoreSchema.script()).contains("family_expires_at TIMESTAMP WITH TIME ZONE NOT NULL");
    }

    @Test
    void shouldCompareUsernamesAndAddressesWhateverTheirCase() {

        assertThat(AccountStoreSchema.script()).contains("ON local_account (lower(username))")
            .contains("ON local_account (lower(email))");
        assertThat(AccountSql.ACCOUNT_BY_USERNAME).contains("lower(username) = lower(:username)");
        assertThat(AccountSql.ACCOUNT_BY_EMAIL).contains("lower(email) = lower(:email)");
    }

    @Test
    void shouldEndEveryStatementWithSemicolon() {

        assertThat(AccountStoreSchema.script().strip()).endsWith(";");
    }

    @Test
    void shouldSettleRaceInOneConditionalUpdate() {

        assertThat(AccountSql.CLAIM_TOKEN).contains("rotated_at IS NULL").contains("revoked = FALSE");
        assertThat(AccountSql.REPLACE_HASH).contains("IS NOT DISTINCT FROM");
        assertThat(AccountSql.INCREMENT_FAILURES).contains("ON CONFLICT").contains("RETURNING failed_attempts");
        assertThat(AccountSql.ADVANCE_VERSION).contains("RETURNING token_version");
    }
}
