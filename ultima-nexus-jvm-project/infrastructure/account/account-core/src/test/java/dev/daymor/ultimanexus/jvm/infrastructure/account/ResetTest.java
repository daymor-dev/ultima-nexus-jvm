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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Forgot and reset: no enumeration, no sign-in, every session ended. */
class ResetTest {

    /** Failed sign-ins that lock an account. */
    private static final int LOCKING_FAILURES = 6;

    /** Seconds past the resend interval. */
    private static final long PAST_INTERVAL_SECONDS = 61;

    /** Minutes past the life of a reset code. */
    private static final long PAST_RESET_MINUTES = 31;

    private static Throwable forgot(final FlowFixture fixture, final String address) {

        return Publishers.failureOf(fixture.recovery.forgot(address, FlowFixture.LOCALE));
    }

    private static Throwable reset(final FlowFixture fixture, final String code, final String password) {

        return Publishers.failureOf(fixture.recovery.reset(code, password, FlowFixture.LOCALE));
    }

    private static void lock(final FlowFixture fixture, final Account account) {

        for (int attempt = 0; attempt < LOCKING_FAILURES; attempt++) {

            failedSignIn(fixture, account);
        }
    }

    private static void failedSignIn(final FlowFixture fixture, final Account account) {

        Publishers.failureOf(
            fixture.base.signIn.signIn(new SignInRequest(account.username(), AccountFixture.WRONG_PASSWORD)));
    }

    private static String sentCode(final FlowFixture fixture, final Account account) {

        assertThat(forgot(fixture, account.email())).isNull();
        return fixture.mails.lastCodeTo(account.email());
    }

    @Test
    void shouldMailCodeOnlyToAnActiveAccountWithConfirmedAddressAndAnswerAllTheSame() {

        final FlowFixture fixture = new FlowFixture();
        final Account active = fixture.base.activeAccount();
        final Account pending = fixture.base.account("pending-one", AccountStatus.PENDING);
        final Account disabled = fixture.base.account("disabled-one", AccountStatus.DISABLED);

        assertThat(forgot(fixture, active.email())).isNull();
        assertThat(forgot(fixture, pending.email())).isNull();
        assertThat(forgot(fixture, disabled.email())).isNull();
        assertThat(forgot(fixture, "nobody@example.org")).isNull();

        assertThat(fixture.mails.all()).hasSize(1);
        assertThat(fixture.mails.last(active.email()).subject()).isEqualTo("Reset your password");
    }

    @Test
    void shouldSendNothingMoreInsideTheResendInterval() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();

        forgot(fixture, account.email());
        forgot(fixture, account.email());
        assertThat(fixture.mails.to(account.email())).hasSize(1);

        fixture.base.clock.advance(Duration.ofSeconds(PAST_INTERVAL_SECONDS));
        forgot(fixture, account.email());
        assertThat(fixture.mails.to(account.email())).hasSize(2);
    }

    @Test
    void shouldSetThePasswordAndEndEverySessionOfTheAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse first = fixture.base.signInAs(account.username());
        final TokenResponse second = fixture.base.signInAs(account.username());
        final String code = sentCode(fixture, account);

        assertThat(reset(fixture, code, FlowFixture.NEW_PASSWORD)).isNull();

        assertThat(Publishers.failureOf(fixture.base.families.refresh(first.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.failureOf(fixture.base.families.refresh(second.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.await(fixture.base.check.accepts(fixture.base.decode(first.accessToken()).getClaims())))
            .isFalse();
        assertThat(Publishers
            .failureOf(fixture.base.signIn.signIn(new SignInRequest(account.username(), AccountFixture.PASSWORD))))
            .isInstanceOf(SignInRefusedException.class);
        assertThat(Publishers
            .await(fixture.base.signIn.signIn(new SignInRequest(account.username(), FlowFixture.NEW_PASSWORD)))
            .accessToken()).isNotBlank();
        assertThat(fixture.mails.last(account.email()).subject()).isEqualTo("Your password was changed");
    }

    @Test
    void doesNotSignIn() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final String code = sentCode(fixture, account);
        final int tokensBefore = fixture.base.tokens.all().size();

        final Throwable outcome = reset(fixture, code, FlowFixture.NEW_PASSWORD);

        assertThat(outcome).isNull();
        assertThat(fixture.base.tokens.all()).as("a reset opens no session").hasSize(tokensBefore);
    }

    @Test
    void shouldRefuseSecondUseOfTheCodeAndCodeOfAnotherPurpose() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final String code = sentCode(fixture, account);
        reset(fixture, code, FlowFixture.NEW_PASSWORD);

        assertThat(reset(fixture, code, FlowFixture.OTHER_PASSWORD)).isInstanceOf(OneTimeTokenRefusedException.class);
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).passwordHash()).satisfies(
            hash -> assertThat(AccountFixture.sharedHashing().matches(FlowFixture.NEW_PASSWORD, hash)).isTrue());
    }

    @Test
    void shouldRefuseAnExpiredCode() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final String code = sentCode(fixture, account);
        fixture.base.clock.advance(Duration.ofMinutes(PAST_RESET_MINUTES));

        assertThat(reset(fixture, code, FlowFixture.NEW_PASSWORD)).isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldKeepTheCodeWhenThePasswordBreaksThePolicy() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final String code = sentCode(fixture, account);

        assertThat(reset(fixture, code, "short")).isInstanceOf(InvalidAccountRequestException.class);
        assertThat(reset(fixture, code, FlowFixture.NEW_PASSWORD)).isNull();
    }

    @Test
    void shouldWorkWhileTheAccountIsLockedAndLiftTheLock() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();

        lock(fixture, account);
        assertThat(Publishers.await(fixture.base.states.current(account.id())).isLockedAt(fixture.base.clock.instant()))
            .isTrue();

        reset(fixture, sentCode(fixture, account), FlowFixture.NEW_PASSWORD);

        assertThat(Publishers
            .await(fixture.base.signIn.signIn(new SignInRequest(account.username(), FlowFixture.NEW_PASSWORD)))
            .accessToken()).isNotBlank();
    }

    @Test
    void shouldRefuseTheResetOfAnAccountThatIsNoLongerActive() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final String code = sentCode(fixture, account);
        fixture.base.accounts.put(new Account(account.id(), account.username(), account.email(), AccountStatus.DISABLED,
            account.passwordHash(), account.roles(), account.emailVerifiedAt()));

        assertThat(reset(fixture, code, FlowFixture.NEW_PASSWORD)).isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldRefuseAnAddressThatIsNotOne() {

        final FlowFixture fixture = new FlowFixture();

        assertThat(forgot(fixture, "no-at-sign")).isInstanceOf(InvalidAccountRequestException.class);
        assertThat(fixture.mails.all()).isEmpty();
    }
}
