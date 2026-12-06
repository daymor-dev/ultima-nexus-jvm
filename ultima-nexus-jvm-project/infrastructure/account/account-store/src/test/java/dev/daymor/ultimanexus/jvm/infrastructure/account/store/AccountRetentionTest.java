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

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryColumn;

import static org.assertj.core.api.Assertions.assertThat;

/** What the account module purges, and the promises its purge relies on. */
class AccountRetentionTest {

    /** The most rows one run may delete. */
    private static final long MOST_ROWS_A_RUN = 100_000L;

    /** The column the sign-in purge is keyed on. */
    private static final String AUTHENTICATED_AT = "authenticated_at";

    /** The default family lifetime, in days. */
    private static final long DEFAULT_FAMILY_DAYS = 90;

    /** A configured family lifetime, in days. */
    private static final long FAMILY_DAYS = 30;

    /** The days a rotated refresh token is kept past its expiry. */
    private static final long REFRESH_DAYS = 7;

    @Test
    void shouldPurgeTheFourTablesThatGrowWithoutBound() {

        final List<AccountRetention.Purge> purges = AccountRetention.purges();

        assertThat(purges).extracting(purge -> purge.target().table())
            .containsExactly("account_refresh_token", "account_sign_in", "account_one_time_token",
                "account_federated_code");
        assertThat(purges).extracting(purge -> purge.target().name())
            .containsExactly(AccountRetention.REFRESH_TOKENS, AccountRetention.SIGN_INS,
                AccountRetention.ONE_TIME_TOKENS, AccountRetention.FEDERATED_CODES);
        assertThat(purges).allSatisfy(purge -> {

            assertThat(purge.target().idColumn()).isEqualTo("id");
            assertThat(purge.target().expiryColumn()).isIn("expires_at", AUTHENTICATED_AT);
            assertThat(purge.target().expiryType()).isEqualTo(ExpiryColumn.INSTANT);
        });
    }

    @Test
    void shouldOnlyPurgeByAnIndexedColumnSoPurgeNeverScansTheTable() {

        final String script = AccountStoreSchema.script();

        for (final AccountRetention.Purge purge: AccountRetention.purges()) {

            assertThat(script).containsPattern("CREATE INDEX IF NOT EXISTS \\w+ ON "
                + purge.target().table()
                + " \\("
                + purge.target().expiryColumn()
                + "\\)");
        }
    }

    @Test
    void shouldKeepSpentRefreshTokenForDaysSoItsReuseIsStillRecognised() {

        final AccountRetention.Purge refresh = AccountRetention.purges().get(0);

        assertThat(refresh.policy().retention()).isEqualTo(Duration.ofDays(REFRESH_DAYS));
        assertThat(refresh.policy().retention()).isGreaterThan(Duration.ofDays(1));
    }

    @Test
    void shouldKeepSignInForTheFamilyLifetimePlusMarginCountedFromItsTime() {

        final AccountRetention.Purge defaults = signIns(AccountRetention.purges());
        final AccountRetention.Purge shorter = signIns(AccountRetention.purges(Duration.ofDays(FAMILY_DAYS)));

        assertThat(defaults.target().expiryColumn()).isEqualTo(AUTHENTICATED_AT);
        assertThat(defaults.policy().retention()).as("the default family lifetime is 90 days")
            .isEqualTo(Duration.ofDays(DEFAULT_FAMILY_DAYS + AccountRetention.SIGN_IN_MARGIN_DAYS));
        assertThat(shorter.policy().retention())
            .isEqualTo(Duration.ofDays(FAMILY_DAYS + AccountRetention.SIGN_IN_MARGIN_DAYS));
    }

    private static AccountRetention.Purge signIns(final List<AccountRetention.Purge> purges) {

        return purges.stream()
            .filter(purge -> AccountRetention.SIGN_INS.equals(purge.target().name()))
            .findFirst()
            .orElseThrow();
    }

    @Test
    void shouldBoundEveryRunByItsBatchesAndRunHourly() {

        for (final AccountRetention.Purge purge: AccountRetention.purges()) {

            assertThat(purge.policy().runLimit()).isPositive().isLessThanOrEqualTo(MOST_ROWS_A_RUN);
        }
        assertThat(AccountRetention.CRON).isEqualTo("0 0 * * * *");
    }
}
