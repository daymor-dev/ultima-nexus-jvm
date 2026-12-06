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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredRefreshToken;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Decisions D7 and D5: a single-use opaque refresh token stored as its hash, family revocation on reuse, exactly one
 * winner of a race, an idle lifetime and an absolute family lifetime no rotation extends.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RefreshFamiliesTest {

    /** How many callers present the same token at once. */
    private static final int RACERS = 16;

    /** The length of a refresh token, in hexadecimal characters. */
    private static final int TOKEN_LENGTH = 64;

    /** A token far longer than any this module issues. */
    private static final int OVERSIZED = 10_000;

    /** The days a refresh token stays valid without being used. */
    private static final long IDLE_DAYS = 30;

    /** The number of refreshes that walk a session towards the end of its family. */
    private static final int HOPS = 8;

    /** The days between two of those refreshes. */
    private static final long HOP_DAYS = 10;

    /** The days left when the walk ends. */
    private static final long LAST_HOP_DAYS = 9;

    /** The shorter access lifetime of the settings test, in minutes. */
    private static final long SHORT_MINUTES = 5;

    /** The family lifetime the tests give a session. */
    private static final Duration FAMILY = Duration.ofDays(90);

    private static TokenResponse open(final AccountFixture fixture) {

        return fixture.signInAs(AccountFixture.USERNAME);
    }

    @Test
    void shouldRotatePresentedTokenIntoNewPairOfTheSameFamily() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse first = open(fixture);

        fixture.clock.advance(Duration.ofSeconds(1));

        final TokenResponse second = Publishers.await(fixture.families.refresh(first.refreshToken()));

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(second.accessToken()).isNotEqualTo(first.accessToken());
        assertThat(fixture.tokens.all()).extracting(StoredRefreshToken::familyId)
            .containsOnly(fixture.tokens.all().getFirst().familyId());
    }

    @Test
    void shouldStoreOnlyTheHashOfTheSecret() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();

        final TokenResponse pair = open(fixture);

        assertThat(fixture.tokens.all()).singleElement().satisfies(stored -> {

            assertThat(stored.tokenHash()).isEqualTo(TokenSecrets.hash(pair.refreshToken())).hasSize(TOKEN_LENGTH);
            assertThat(stored.tokenHash()).isNotEqualTo(pair.refreshToken());
        });
    }

    @Test
    void reuseRevokesFamily() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse first = open(fixture);
        final TokenResponse second = Publishers.await(fixture.families.refresh(first.refreshToken()));

        final Throwable replay = Publishers.failureOf(fixture.families.refresh(first.refreshToken()));
        final Throwable child = Publishers.failureOf(fixture.families.refresh(second.refreshToken()));

        assertThat(replay).isInstanceOf(RefreshRefusedException.class);
        assertThat(child).as("the token the replay's rotation produced is revoked with its family")
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(fixture.tokens.all()).allMatch(StoredRefreshToken::revoked);
        assertThat(fixture.events.all()).extracting(AccountEvent::type)
            .contains(AccountEventType.REFRESH_REUSE_DETECTED);
    }

    @Test
    void reuseLeavesAnotherSignInOfTheSameAccountAlone() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse laptop = open(fixture);
        final TokenResponse phone = open(fixture);
        Publishers.await(fixture.families.refresh(laptop.refreshToken()));

        Publishers.failureOf(fixture.families.refresh(laptop.refreshToken()));

        assertThat(Publishers.await(fixture.families.refresh(phone.refreshToken())).accessToken()).isNotBlank();
    }

    @Test
    void concurrentRefreshOneWinner() throws Exception {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse pair = open(fixture);
        final List<Callable<Boolean>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> Publishers.failureOf(fixture.families.refresh(pair.refreshToken())) == null);
        }
        final List<Boolean> outcomes = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(RACERS)) {

            for (final Future<Boolean> outcome: executor.invokeAll(racers)) {

                outcomes.add(outcome.get());
            }
        }

        assertThat(outcomes).filteredOn(Boolean::booleanValue).hasSize(1);
        assertThat(fixture.tokens.all().stream().filter(token -> token.rotatedAt() == null)).hasSize(1);
    }

    @Test
    void shouldRefuseAnUnknownEmptyOrOversizedToken() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();

        assertThat(Publishers.failureOf(fixture.families.refresh(TokenSecrets.generate())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.failureOf(fixture.families.refresh(""))).isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.failureOf(fixture.families.refresh("x".repeat(OVERSIZED))))
            .isInstanceOf(RefreshRefusedException.class);
    }

    @Test
    void shouldRefuseTokenThatWasIdleLongerThanItsLifetime() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse pair = open(fixture);

        fixture.clock.advance(Duration.ofDays(IDLE_DAYS).plusSeconds(1));

        assertThat(Publishers.failureOf(fixture.families.refresh(pair.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
    }

    @Test
    void shouldRefuseTokenOfAnAccountThatMayNoLongerSignIn() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final TokenResponse pair = open(fixture);
        fixture.accounts.put(new Account(account.id(), account.username(), account.email(), AccountStatus.DISABLED,
            account.passwordHash(), account.roles(), account.emailVerifiedAt()));

        assertThat(Publishers.failureOf(fixture.families.refresh(pair.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
    }

    @Test
    void endingSessionRevokesItsFamilyOnly() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse laptop = open(fixture);
        final TokenResponse phone = open(fixture);

        Publishers.await(fixture.families.end(laptop.refreshToken()));

        assertThat(Publishers.failureOf(fixture.families.refresh(laptop.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.await(fixture.families.refresh(phone.refreshToken())).accessToken()).isNotBlank();
    }

    @Test
    void endingSessionWithAnUnknownTokenIsNotAnError() {

        final AccountFixture fixture = new AccountFixture();

        Publishers.await(fixture.families.end(TokenSecrets.generate()));
    }

    @Test
    void rotationNeverExtendsPastFamilyCap() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final Instant signedIn = fixture.clock.instant();
        TokenResponse pair = open(fixture);

        for (int step = 0; step < HOPS; step++) {

            fixture.clock.advance(Duration.ofDays(HOP_DAYS));
            pair = Publishers.await(fixture.families.refresh(pair.refreshToken()));
        }

        final Instant familyEnd = signedIn.plus(FAMILY);
        final StoredRefreshToken newest = fixture.tokens.byHash(TokenSecrets.hash(pair.refreshToken()));
        assertThat(fixture.clock.instant()).isEqualTo(signedIn.plus(Duration.ofDays(HOPS * HOP_DAYS)));
        assertThat(newest.familyExpiresAt()).isEqualTo(familyEnd);
        assertThat(newest.expiresAt()).as("idle lifetime would reach day 110").isEqualTo(familyEnd);
        assertThat(fixture.tokens.all())
            .allSatisfy(token -> assertThat(token.expiresAt()).isBeforeOrEqualTo(familyEnd));
    }

    @Test
    void shouldRefuseAnyRotationAfterTheFamilyEndsEvenForTokenThatWasUsedYesterday() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        TokenResponse pair = open(fixture);

        for (int step = 0; step < HOPS; step++) {

            fixture.clock.advance(Duration.ofDays(HOP_DAYS));
            pair = Publishers.await(fixture.families.refresh(pair.refreshToken()));
        }
        fixture.clock.advance(Duration.ofDays(LAST_HOP_DAYS));
        pair = Publishers.await(fixture.families.refresh(pair.refreshToken()));
        fixture.clock.advance(Duration.ofDays(1).plusSeconds(1));

        assertThat(Publishers.failureOf(fixture.families.refresh(pair.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
    }

    @Test
    void shouldGiveRefreshOnlyTheAccessLifetimeOfTheSettings() {

        final AccountSettings fiveMinutes
            = AccountSettings.defaults().toBuilder().accessLifetime(Duration.ofMinutes(SHORT_MINUTES)).build();
        final AccountFixture fixture = new AccountFixture(fiveMinutes);
        fixture.activeAccount();

        final TokenResponse pair = open(fixture);

        assertThat(pair.expiresInSeconds()).isEqualTo(Duration.ofMinutes(SHORT_MINUTES).toSeconds());
        assertThat(fixture.decode(pair.accessToken()).getExpiresAt())
            .isEqualTo(fixture.clock.instant().plus(Duration.ofMinutes(SHORT_MINUTES)));
    }
}
