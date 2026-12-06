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
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;

/**
 * Decisions D1, D3 and D4 at the service: backoff, a single refusal that pays one verification whatever its cause,
 * and the replacement of a weak hash after a successful sign-in.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SignInServiceTest {

    /** A username nobody holds. */
    private static final String STRANGER = "nobody-here";

    /** The failures that lock an account under the default schedule. */
    private static final int LOCKING = 4;

    /** The failures tolerated before any lock. */
    private static final int FREE = 3;

    /** The failures of a guesser who keeps trying while locked. */
    private static final int PERSISTENT = 10;

    /** The failures of a guesser who locks the account for good measure. */
    private static final int MANY = 6;

    /** The causes of refusal the enumeration test compares. */
    private static final int CAUSES = 5;

    /** The minutes an access token stays valid. */
    private static final long ACCESS_MINUTES = 15;

    /** The length of a refresh token, in hexadecimal characters. */
    private static final int TOKEN_LENGTH = 64;

    /** The account whose address is not confirmed. */
    private static final String PENDING = "pending-person";

    /** The account switched off. */
    private static final String DISABLED = "disabled-person";

    /** The account locked by repeated failures. */
    private static final String LOCKED = "locked-person";

    private static SignInRequest request(final String username, final String password) {

        return new SignInRequest(username, password);
    }

    private static void failTimes(final AccountFixture fixture, final String username, final int times) {

        for (int attempt = 0; attempt < times; attempt++) {

            Publishers.failureOf(fixture.signIn.signIn(request(username, AccountFixture.WRONG_PASSWORD)));
        }
    }

    private static Account withHash(final Account account, final String hash) {

        return new Account(account.id(), account.username(), account.email(), account.status(), hash, account.roles(),
            account.emailVerifiedAt());
    }

    @Test
    void shouldIssueTokenPairForTheRightPassword() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();

        final TokenResponse pair = fixture.signInAs(AccountFixture.USERNAME);
        final Jwt claims = fixture.decode(pair.accessToken());

        assertThat(claims.getSubject()).isEqualTo(account.id().toString());
        assertThat(pair.refreshToken()).hasSize(TOKEN_LENGTH);
        assertThat(pair.expiresInSeconds()).isEqualTo(Duration.ofMinutes(ACCESS_MINUTES).toSeconds());
        assertThat(claims.<Number>getClaim("auth_time").longValue())
            .isEqualTo(fixture.clock.instant().getEpochSecond());
    }

    @Test
    void shouldMatchTheUsernameIgnoringLetterCase() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();

        assertThat(fixture.signInAs("MALCOLM").accessToken()).isNotBlank();
    }

    @Test
    void identicalRefusalAcrossFiveCauses() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        fixture.account(PENDING, AccountStatus.PENDING);
        fixture.account(DISABLED, AccountStatus.DISABLED);
        final Account locked = fixture.account(LOCKED, AccountStatus.ACTIVE);
        failTimes(fixture, locked.username(), LOCKING);

        final List<Throwable> refusals
            = List.of(Publishers.failureOf(fixture.signIn.signIn(request(STRANGER, AccountFixture.PASSWORD))),
                Publishers
                    .failureOf(fixture.signIn.signIn(request(AccountFixture.USERNAME, AccountFixture.WRONG_PASSWORD))),
                Publishers.failureOf(fixture.signIn.signIn(request(PENDING, AccountFixture.PASSWORD))),
                Publishers.failureOf(fixture.signIn.signIn(request(DISABLED, AccountFixture.PASSWORD))),
                Publishers.failureOf(fixture.signIn.signIn(request(LOCKED, AccountFixture.PASSWORD))));

        assertThat(refusals).hasSize(CAUSES)
            .allSatisfy(refusal -> assertThat(refusal).isInstanceOf(SignInRefusedException.class));
        assertThat(refusals).extracting(Throwable::getMessage).containsOnly(refusals.getFirst().getMessage());
        assertThat(refusals).extracting(refusal -> ((SignInRefusedException) refusal).getCode())
            .containsOnly(SignInRefusedException.CODE);
    }

    @Test
    void everyCauseOfRefusalPaysExactlyOneVerification() {

        final PasswordHashing hashing = spy(PasswordHashing.withDefaults());
        final AccountFixture fixture = new AccountFixture(AccountSettings.defaults(), hashing);
        fixture.activeAccount();
        fixture.account(PENDING, AccountStatus.PENDING);
        final Account locked = fixture.account(LOCKED, AccountStatus.ACTIVE);
        failTimes(fixture, locked.username(), LOCKING);
        clearInvocations(hashing);

        Publishers.failureOf(fixture.signIn.signIn(request(STRANGER, AccountFixture.PASSWORD)));
        then(hashing).should(times(1)).matches(anyString(), anyString());
        clearInvocations(hashing);

        Publishers.failureOf(fixture.signIn.signIn(request(AccountFixture.USERNAME, AccountFixture.WRONG_PASSWORD)));
        then(hashing).should(times(1)).matches(anyString(), anyString());
        clearInvocations(hashing);

        Publishers.failureOf(fixture.signIn.signIn(request(PENDING, AccountFixture.PASSWORD)));
        then(hashing).should(times(1)).matches(anyString(), anyString());
        clearInvocations(hashing);

        Publishers.failureOf(fixture.signIn.signIn(request(LOCKED, AccountFixture.PASSWORD)));
        then(hashing).should(times(1)).matches(anyString(), anyString());
    }

    @Test
    void anUnknownUsernameIsCheckedAgainstTheDummyHashGeneratedAtStartUp() {

        final PasswordHashing hashing = spy(PasswordHashing.withDefaults());
        final AccountFixture fixture = new AccountFixture(AccountSettings.defaults(), hashing);

        Publishers.failureOf(fixture.signIn.signIn(request(STRANGER, AccountFixture.PASSWORD)));

        then(hashing).should(times(1)).matches(AccountFixture.PASSWORD, hashing.dummyHash());
    }

    @Test
    void anAccountWithoutPasswordIsCheckedAgainstTheDummyHashToo() {

        final PasswordHashing hashing = spy(PasswordHashing.withDefaults());
        final AccountFixture fixture = new AccountFixture(AccountSettings.defaults(), hashing);
        fixture.accounts.put(withHash(fixture.activeAccount(), null));

        final Throwable refusal
            = Publishers.failureOf(fixture.signIn.signIn(request(AccountFixture.USERNAME, AccountFixture.PASSWORD)));

        assertThat(refusal).isInstanceOf(SignInRefusedException.class);
        then(hashing).should(times(1)).matches(AccountFixture.PASSWORD, hashing.dummyHash());
    }

    @Test
    void shouldKeepNoStateForUsernameNobodyHolds() {

        final AccountFixture fixture = new AccountFixture();

        failTimes(fixture, STRANGER, CAUSES);

        assertThat(fixture.states.size()).isZero();
    }

    @Test
    void shouldRefusePasswordLongerThanThePolicyAllowsWithoutHashingIt() {

        final PasswordHashing hashing = spy(PasswordHashing.withDefaults());
        final AccountFixture fixture = new AccountFixture(AccountSettings.defaults(), hashing);
        fixture.activeAccount();
        clearInvocations(hashing);

        final Throwable refusal = Publishers.failureOf(
            fixture.signIn.signIn(request(AccountFixture.USERNAME, "x".repeat(PasswordPolicy.MAX_LENGTH + 1))));

        assertThat(refusal).isInstanceOf(SignInRefusedException.class);
        then(hashing).should(never()).matches(anyString(), anyString());
    }

    @Test
    void lockDoublesAndCaps() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();

        failTimes(fixture, AccountFixture.USERNAME, FREE);
        assertThat(Publishers.await(fixture.states.current(account.id())).lockedUntil()).isNull();

        failTimes(fixture, AccountFixture.USERNAME, 1);
        final Instant firstLock = Publishers.await(fixture.states.current(account.id())).lockedUntil();
        assertThat(firstLock).isEqualTo(fixture.clock.instant().plusSeconds(1));

        fixture.clock.advance(Duration.ofSeconds(1));
        failTimes(fixture, AccountFixture.USERNAME, 1);
        final Instant secondLock = Publishers.await(fixture.states.current(account.id())).lockedUntil();
        assertThat(secondLock).isEqualTo(fixture.clock.instant().plusSeconds(2));
    }

    @Test
    void shouldRefuseTheRightPasswordWhileLockedAndAcceptItWhenTheLockEnds() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        failTimes(fixture, AccountFixture.USERNAME, LOCKING);

        assertThat(
            Publishers.failureOf(fixture.signIn.signIn(request(AccountFixture.USERNAME, AccountFixture.PASSWORD))))
            .isInstanceOf(SignInRefusedException.class);

        fixture.clock.advance(Duration.ofSeconds(1));

        assertThat(fixture.signInAs(AccountFixture.USERNAME).accessToken()).isNotBlank();
    }

    @Test
    void shouldNeitherCountNorExtendWhileLocked() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        failTimes(fixture, AccountFixture.USERNAME, LOCKING);
        final SignInState locked = Publishers.await(fixture.states.current(account.id()));

        failTimes(fixture, AccountFixture.USERNAME, PERSISTENT);

        assertThat(Publishers.await(fixture.states.current(account.id()))).isEqualTo(locked);
    }

    @Test
    void shouldClearTheCounterAfterSuccessfulSignIn() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        failTimes(fixture, AccountFixture.USERNAME, 2);

        fixture.signInAs(AccountFixture.USERNAME);

        assertThat(Publishers.await(fixture.states.current(account.id())).failedAttempts()).isZero();
    }

    @Test
    void resetStillWorksWhenLocked() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        failTimes(fixture, AccountFixture.USERNAME, MANY);
        assertThat(Publishers.await(fixture.states.current(account.id())).isLockedAt(fixture.clock.instant())).isTrue();

        Publishers.await(fixture.signIn.releaseBackoff(account.id()));

        assertThat(fixture.signInAs(AccountFixture.USERNAME).accessToken()).isNotBlank();
    }

    @Test
    void shouldNotCountFailureWhenTheRightPasswordMeetsPendingAccount() {

        final AccountFixture fixture = new AccountFixture();
        final Account pending = fixture.account(PENDING, AccountStatus.PENDING);

        Publishers.failureOf(fixture.signIn.signIn(request(PENDING, AccountFixture.PASSWORD)));

        assertThat(Publishers.await(fixture.states.current(pending.id())).failedAttempts()).isZero();
    }

    @Test
    void verifyPasswordCountsTowardsTheSameBackoffAsSignIn() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();

        for (int attempt = 0; attempt < LOCKING; attempt++) {

            Publishers.failureOf(fixture.signIn.verifyPassword(account.id(), AccountFixture.WRONG_PASSWORD));
        }

        assertThat(
            Publishers.failureOf(fixture.signIn.signIn(request(AccountFixture.USERNAME, AccountFixture.PASSWORD))))
            .isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void verifyPasswordReturnsTheAccountForTheRightPassword() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();

        assertThat(Publishers.await(fixture.signIn.verifyPassword(account.id(), AccountFixture.PASSWORD)).id())
            .isEqualTo(account.id());
    }

    @Test
    void shouldPublishWhatHappened() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();

        failTimes(fixture, AccountFixture.USERNAME, LOCKING);
        fixture.clock.advance(Duration.ofSeconds(1));
        fixture.signInAs(AccountFixture.USERNAME);

        assertThat(fixture.events.all()).extracting(AccountEvent::type)
            .contains(AccountEventType.SIGN_IN_FAILED, AccountEventType.ACCOUNT_LOCKED,
                AccountEventType.SIGN_IN_SUCCEEDED);
    }
}
