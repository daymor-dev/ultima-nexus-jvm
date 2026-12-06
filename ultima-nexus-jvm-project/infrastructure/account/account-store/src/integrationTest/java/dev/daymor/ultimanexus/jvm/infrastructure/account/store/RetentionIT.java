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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.account.StoredOneTimeToken;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredRefreshToken;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

import static org.assertj.core.api.Assertions.assertThat;

/** The purges of the account tables: expired rows go, a rotated token stays inside the reuse-detection margin. */
class RetentionIT extends StoreItSupport {

    /** The count of rows a purge deleted. */
    private static final String DELETED = "deleted";

    /** The purpose of the codes. */
    private static final String PURPOSE = "PASSWORD_RESET";

    /** The characters of a code hash. */
    private static final int CODE_LENGTH = 64;

    /** The minutes of half an hour. */
    private static final long HALF_HOUR = 30;

    /** Seconds in a minute. */
    private static final long ONE_MINUTE = 60;

    /** Days a code was issued before it expired. */
    private static final long THREE_DAYS = 3;

    /** Minutes a hand-off code has left. */
    private static final long FIVE_MINUTES = 5;

    /** A rotated token inside the margin. */
    private static final String ROTATED_INSIDE = "rotated-inside";

    /** A rotated token outside the margin. */
    private static final String ROTATED_OUTSIDE = "rotated-outside";

    /** An unused token outside the margin. */
    private static final String UNUSED_OUTSIDE = "unused-outside";

    /** A token that has not expired. */
    private static final String STILL_VALID = "still-valid";

    /** A hand-off code that has not expired. */
    private static final String LIVE_CODE = "live-code";

    /** The days a sign-in is kept: the default family lifetime and the margin. */
    private static final long SIGN_IN_DAYS = 90 + AccountRetention.SIGN_IN_MARGIN_DAYS;

    /** The most days a rotated refresh token is kept past its expiry. */
    private static final long REFRESH_DAYS = 7;

    private static StoredRefreshToken expiredToken(final String hash, final Duration ago, final boolean rotated) {

        final Instant expired = Instant.now().minus(ago);
        Instant rotatedAt = null;

        if (rotated) {

            rotatedAt = expired.minusSeconds(ONE_MINUTE);
        }
        return new StoredRefreshToken(UUID.randomUUID(), UUID.randomUUID(), hash, expired,
            expired.plusSeconds(ONE_MINUTE), rotatedAt, false);
    }

    private static RecordingSchedule registered(final Stores stores) {

        final RecordingSchedule schedule = new RecordingSchedule();
        StoreDatabase.registerRetention(stores, schedule, Clock.systemUTC(), ExpiryPolicies.declared());
        return schedule;
    }

    private static int count(final String table) {

        return StoreDatabase.template().queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRegisterOnePurgePerTableUnderItsName(final Stores stores) {

        final RecordingSchedule schedule = registered(stores);

        assertThat(schedule.schedules()).extracting(ScheduleDefinition::name)
            .containsExactlyInAnyOrder(AccountRetention.REFRESH_TOKENS, AccountRetention.SIGN_INS,
                AccountRetention.ONE_TIME_TOKENS, AccountRetention.FEDERATED_CODES);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void rotatedTokenKeptInsideMargin(final Stores stores) {

        await(stores.tokens().save(expiredToken(ROTATED_INSIDE, Duration.ofDays(REFRESH_DAYS - 1), true)));
        await(stores.tokens().save(expiredToken(ROTATED_OUTSIDE, Duration.ofDays(REFRESH_DAYS + 1), true)));
        await(stores.tokens().save(expiredToken(UNUSED_OUTSIDE, Duration.ofDays(REFRESH_DAYS + 1), false)));
        await(stores.tokens().save(token(UUID.randomUUID(), UUID.randomUUID(), STILL_VALID)));

        registered(stores).run(AccountRetention.REFRESH_TOKENS);

        assertThat(await(stores.tokens().findByHash(ROTATED_INSIDE)))
            .as("a spent token must still be recognised as spent, or its reuse would not revoke the family")
            .isNotNull();
        assertThat(await(stores.tokens().findByHash(ROTATED_OUTSIDE))).isNull();
        assertThat(await(stores.tokens().findByHash(UNUSED_OUTSIDE))).isNull();
        assertThat(await(stores.tokens().findByHash(STILL_VALID))).isNotNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldPurgeOnlyTheExpiredOneTimeCodes(final Stores stores) {

        final Instant now = Instant.now();
        final UUID account = UUID.randomUUID();
        await(stores.oneTimeTokens()
            .save(new StoredOneTimeToken(account, PURPOSE, "a".repeat(CODE_LENGTH), now.minus(Duration.ofDays(2)), null,
                null, now.minus(Duration.ofDays(THREE_DAYS)))));
        await(stores.oneTimeTokens()
            .save(new StoredOneTimeToken(account, PURPOSE, "b".repeat(CODE_LENGTH), now.minus(Duration.ofHours(1)),
                null, null, now.minus(Duration.ofHours(2)))));
        await(stores.oneTimeTokens()
            .save(new StoredOneTimeToken(account, PURPOSE, "c".repeat(CODE_LENGTH),
                now.plus(Duration.ofMinutes(HALF_HOUR)), null, null, now)));

        registered(stores).run(AccountRetention.ONE_TIME_TOKENS);

        assertThat(await(stores.oneTimeTokens().findByHash("a".repeat(CODE_LENGTH)))).isNull();
        assertThat(await(stores.oneTimeTokens().findByHash("b".repeat(CODE_LENGTH)))).as("inside the day of margin")
            .isNotNull();
        assertThat(await(stores.oneTimeTokens().findByHash("c".repeat(CODE_LENGTH)))).isNotNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldReportWhatEachPurgeDidSoAnEmptyRunSaysNothingToDo(final Stores stores) {

        final Instant now = Instant.now();
        final UUID account = UUID.randomUUID();
        final RecordingSchedule schedule = registered(stores);

        final ScheduleRunDetail empty = schedule.run(AccountRetention.ONE_TIME_TOKENS);

        assertThat(empty.reason()).isEqualTo(ScheduleRunDetail.Reason.NOTHING_PENDING);
        assertThat(empty.counts()).containsEntry(DELETED, 0L);

        await(stores.oneTimeTokens()
            .save(new StoredOneTimeToken(account, PURPOSE, "a".repeat(CODE_LENGTH), now.minus(Duration.ofDays(2)), null,
                null, now.minus(Duration.ofDays(THREE_DAYS)))));

        final ScheduleRunDetail purged = schedule.run(AccountRetention.ONE_TIME_TOKENS);

        assertThat(purged.reason()).isEqualTo(ScheduleRunDetail.Reason.COMPLETED);
        assertThat(purged.counts()).containsEntry(DELETED, 1L);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldPurgeTheExpiredHandOffCodes(final Stores stores) {

        final JdbcTemplate template = StoreDatabase.template();
        final Instant now = Instant.now();
        insertCode(template, "expired-code", now.minus(Duration.ofHours(2)));
        insertCode(template, LIVE_CODE, now.plus(Duration.ofMinutes(FIVE_MINUTES)));

        registered(stores).run(AccountRetention.FEDERATED_CODES);

        assertThat(count("account_federated_code")).isEqualTo(1);
        assertThat(template.queryForObject("SELECT code_hash FROM account_federated_code", String.class))
            .isEqualTo(LIVE_CODE);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldPurgeOnlySignInsOlderThanTheFamilyLifetimeAndItsMargin(final Stores stores) {

        final JdbcTemplate template = StoreDatabase.template();
        final Instant now = Instant.now();
        final UUID old = UUID.randomUUID();
        final UUID inside = UUID.randomUUID();
        final UUID recent = UUID.randomUUID();
        final UUID account = UUID.randomUUID();
        insertSignIn(template, old, account, now.minus(Duration.ofDays(SIGN_IN_DAYS + 1)));
        insertSignIn(template, inside, account, now.minus(Duration.ofDays(SIGN_IN_DAYS - 1)));
        insertSignIn(template, recent, account, now);

        registered(stores).run(AccountRetention.SIGN_INS);

        assertThat(signIns(template, old)).as("older than 90 days plus the margin").isZero();
        assertThat(signIns(template, inside)).as("its family may still hold a live token").isEqualTo(1);
        assertThat(signIns(template, recent)).isEqualTo(1);
    }

    private static int signIns(final JdbcTemplate template, final UUID id) {

        return template.queryForObject("SELECT count(*) FROM account_sign_in WHERE id = ?", Integer.class, id);
    }

    private static void insertSignIn(final JdbcTemplate template, final UUID id, final UUID account, final Instant at) {

        template.update("INSERT INTO account_sign_in (id, account_id, authenticated_at) VALUES (?, ?, ?)", id, account,
            at.atOffset(ZoneOffset.UTC));
    }

    private static void insertCode(final JdbcTemplate template, final String hash, final Instant expires) {

        final OffsetDateTime expiry = expires.atOffset(ZoneOffset.UTC);

        template.update("INSERT INTO account_federated_code (id, code_hash, intent, client_id, provider, subject, "
            + "code_challenge, redirect_uri, expires_at) VALUES (?, ?, 'SIGN_IN', 'client', 'google', 'subject', "
            + "'challenge', 'https://example.org/', ?)", UUID.randomUUID(), hash, expiry);
    }
}
