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
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;

import static org.assertj.core.api.Assertions.assertThat;

/** What a signed-in person can change about their credentials, and what each change does to the sessions. */
class CredentialChangeTest {

    /** A new username. */
    private static final String RENAMED = "renamed-person";

    /** Another new username. */
    private static final String RENAMED_AGAIN = "renamed-again";

    /** The characters of a code. */
    private static final int CODE_LENGTH = 64;

    /** The step-up window plus a second, in seconds. */
    private static final long PAST_WINDOW_SECONDS = 301;

    /** The address the account moves to. */
    private static final String MOVED = "moved@example.org";

    private static Account signedUp(final FlowFixture fixture) {

        return fixture.base.activeAccount();
    }

    private static Map<String, Object> claims(final FlowFixture fixture, final TokenResponse pair) {

        return fixture.base.decode(pair.accessToken()).getClaims();
    }

    private static String changeCode(final FlowFixture fixture, final Account account) {

        Publishers.await(fixture.passwordChanges.requestCode(account.id(), FlowFixture.LOCALE));
        return fixture.mails.lastCodeTo(account.email());
    }

    private static Throwable change(
        final FlowFixture fixture, final Account account, final String current, final String code,
        final String replacement) {

        return Publishers.failureOf(
            fixture.passwordChanges.changePassword(account.id(), current, code, replacement, FlowFixture.LOCALE));
    }

    @Test
    void otherSessionsEnded() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final TokenResponse requesting = fixture.base.signInAs(account.username());
        final TokenResponse elsewhere = fixture.base.signInAs(account.username());
        final String code = changeCode(fixture, account);

        final TokenResponse fresh = Publishers.await(fixture.passwordChanges.changePassword(account.id(),
            AccountFixture.PASSWORD, code, FlowFixture.NEW_PASSWORD, FlowFixture.LOCALE));

        assertThat(Publishers.failureOf(fixture.base.families.refresh(elsewhere.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.failureOf(fixture.base.families.refresh(requesting.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.await(fixture.base.check.accepts(claims(fixture, elsewhere)))).isFalse();
        assertThat(Publishers.await(fixture.base.check.accepts(claims(fixture, fresh))))
            .as("the requesting device keeps a working pair")
            .isTrue();
        assertThat(Publishers.await(fixture.base.families.refresh(fresh.refreshToken())).accessToken()).isNotBlank();
        assertThat(fixture.mails.last(account.email()).subject()).isEqualTo("Your password was changed");
    }

    @Test
    void shouldNeedTheMailedCodeAndTheCurrentPassword() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final String code = changeCode(fixture, account);

        assertThat(change(fixture, account, AccountFixture.PASSWORD, "0".repeat(CODE_LENGTH), FlowFixture.NEW_PASSWORD))
            .isInstanceOf(OneTimeTokenRefusedException.class);
        assertThat(change(fixture, account, AccountFixture.WRONG_PASSWORD, code, FlowFixture.NEW_PASSWORD))
            .isInstanceOf(SignInRefusedException.class);
        assertThat(Publishers.await(fixture.base.states.current(account.id())).failedAttempts())
            .as("the wrong password counts towards the backoff")
            .isEqualTo(1);
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).passwordHash())
            .isEqualTo(account.passwordHash());
        assertThat(change(fixture, account, AccountFixture.PASSWORD, code, FlowFixture.NEW_PASSWORD)).isNull();
    }

    @Test
    void shouldRefuseTheCodeOfAnotherAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final Account other = fixture.base.account("other-person", AccountStatus.ACTIVE);
        final String codeOfOther = changeCode(fixture, other);

        assertThat(change(fixture, account, AccountFixture.PASSWORD, codeOfOther, FlowFixture.NEW_PASSWORD))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldKeepTheCodeWhenThePasswordBreaksThePolicy() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final String code = changeCode(fixture, account);

        assertThat(change(fixture, account, AccountFixture.PASSWORD, code, "short"))
            .isInstanceOf(InvalidAccountRequestException.class);
        assertThat(change(fixture, account, AccountFixture.PASSWORD, code, FlowFixture.NEW_PASSWORD)).isNull();
    }

    @Test
    void shouldNotMailCodeToAnAccountWithoutConfirmedAddress() {

        final FlowFixture fixture = new FlowFixture();
        final Account pending = fixture.base.account("pending-two", AccountStatus.PENDING);
        fixture.base.accounts.put(new Account(pending.id(), pending.username(), pending.email(), pending.status(),
            pending.passwordHash(), pending.roles(), null));

        assertThat(Publishers.failureOf(fixture.passwordChanges.requestCode(pending.id(), FlowFixture.LOCALE)))
            .isInstanceOf(InvalidAccountRequestException.class);
        assertThat(fixture.mails.all()).isEmpty();
    }

    @Test
    void shouldGiveFederatedAccountItsFirstPasswordAfterRecentSignInAndEndTheOtherSessions() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        fixture.base.accounts.put(new Account(account.id(), account.username(), account.email(), account.status(), null,
            account.roles(), account.emailVerifiedAt()));
        final TokenResponse requesting = Publishers
            .await(fixture.base.families.open(Publishers.await(fixture.base.accounts.findById(account.id()))));
        final TokenResponse elsewhere = Publishers
            .await(fixture.base.families.open(Publishers.await(fixture.base.accounts.findById(account.id()))));

        final TokenResponse fresh = Publishers.await(fixture.firstPassword.add(account.id(),
            claims(fixture, requesting), FlowFixture.NEW_PASSWORD, FlowFixture.LOCALE));

        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).hasPassword()).isTrue();
        assertThat(Publishers.failureOf(fixture.base.families.refresh(elsewhere.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.await(fixture.base.check.accepts(claims(fixture, fresh)))).isTrue();
        assertThat(Publishers.failureOf(fixture.firstPassword.add(account.id(), claims(fixture, fresh),
            FlowFixture.OTHER_PASSWORD, FlowFixture.LOCALE))).isInstanceOf(InvalidAccountRequestException.class);
    }

    @Test
    void shouldNeedRecentSignInToSetTheFirstPassword() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        fixture.base.accounts.put(new Account(account.id(), account.username(), account.email(), account.status(), null,
            account.roles(), account.emailVerifiedAt()));
        final TokenResponse pair = Publishers
            .await(fixture.base.families.open(Publishers.await(fixture.base.accounts.findById(account.id()))));
        fixture.base.clock.advance(Duration.ofSeconds(PAST_WINDOW_SECONDS));

        assertThat(Publishers.failureOf(fixture.firstPassword.add(account.id(), claims(fixture, pair),
            FlowFixture.NEW_PASSWORD, FlowFixture.LOCALE))).isInstanceOf(StepUpRequiredException.class);
    }

    @Test
    void shouldChangeTheUsernameWithThePasswordOrRecentSignIn() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final TokenResponse pair = fixture.base.signInAs(account.username());

        Publishers.await(fixture.identifierChanges.changeUsername(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, RENAMED));
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).username()).isEqualTo(RENAMED);
        assertThat(Publishers.failureOf(fixture.identifierChanges.changeUsername(account.id(), claims(fixture, pair),
            AccountFixture.WRONG_PASSWORD, "another-name"))).isInstanceOf(SignInRefusedException.class);

        Publishers
            .await(fixture.identifierChanges.changeUsername(account.id(), claims(fixture, pair), null, RENAMED_AGAIN));
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).username()).isEqualTo(RENAMED_AGAIN);

        fixture.base.clock.advance(Duration.ofSeconds(PAST_WINDOW_SECONDS));
        assertThat(Publishers
            .failureOf(fixture.identifierChanges.changeUsername(account.id(), claims(fixture, pair), null, "too-late")))
            .isInstanceOf(StepUpRequiredException.class);
    }

    @Test
    void shouldRefuseTakenOrMalformedUsername() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final Account other = fixture.base.account("taken-name", AccountStatus.ACTIVE);
        final TokenResponse pair = fixture.base.signInAs(account.username());

        assertThat(Publishers.failureOf(fixture.identifierChanges.changeUsername(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, other.username()))).isInstanceOf(AccountConflictException.class);
        assertThat(Publishers.failureOf(fixture.identifierChanges.changeUsername(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, "x"))).isInstanceOf(InvalidAccountRequestException.class);
    }

    @Test
    void shouldChangeTheAddressOnlyAfterTheCodeSentToTheNewAddressAndTellTheOldOne() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final TokenResponse pair = fixture.base.signInAs(account.username());

        Publishers.await(fixture.identifierChanges.requestEmailChange(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, MOVED, FlowFixture.LOCALE));

        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).email()).isEqualTo(account.email());
        assertThat(fixture.mails.to(MOVED)).hasSize(1);
        Publishers.await(fixture.identifierChanges.confirmEmailChange(account.id(), fixture.mails.lastCodeTo(MOVED),
            FlowFixture.LOCALE));

        final Account moved = Publishers.await(fixture.base.accounts.findById(account.id()));
        assertThat(moved.email()).isEqualTo(MOVED);
        assertThat(moved.emailVerifiedAt()).isNotNull();
        assertThat(fixture.mails.last(account.email()).subject())
            .isEqualTo("The email address of your account was changed");
    }

    @Test
    void shouldTellTheCurrentAddressOfTheRequestWithoutNamingTheNewOneOrGivingCode() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final TokenResponse pair = fixture.base.signInAs(account.username());
        final int before = fixture.mails.to(account.email()).size();

        Publishers.await(fixture.identifierChanges.requestEmailChange(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, MOVED, FlowFixture.LOCALE));

        assertThat(fixture.mails.to(account.email())).hasSize(before + 1);
        final Notification notice = fixture.mails.last(account.email());
        assertThat(notice.subject()).isEqualTo("A change of your email address was requested");
        assertThat(notice.textBody()).doesNotContain(MOVED).doesNotContain(MOVED.substring(0, MOVED.indexOf('@')));
        assertThat(fixture.mails.codeIsIn(notice)).isFalse();
        assertThat(fixture.mails.to(MOVED)).hasSize(1);
        assertThat(fixture.mails.codeIsIn(fixture.mails.last(MOVED))).isTrue();
    }

    @Test
    void shouldNotTellTheCurrentAddressWhenTheRequestedAddressBelongsToAnotherAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final Account owner = fixture.base.account("address-holder", AccountStatus.ACTIVE);
        final TokenResponse pair = fixture.base.signInAs(account.username());
        final int before = fixture.mails.to(account.email()).size();

        Publishers.await(fixture.identifierChanges.requestEmailChange(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, owner.email(), FlowFixture.LOCALE));

        assertThat(fixture.mails.to(account.email())).hasSize(before);
    }

    @Test
    void shouldRevertTheAddressAndEndEverySessionWhenTheOldOwnerReportsTheChange() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final TokenResponse pair = fixture.base.signInAs(account.username());
        Publishers.await(fixture.identifierChanges.requestEmailChange(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, MOVED, FlowFixture.LOCALE));
        Publishers.await(fixture.identifierChanges.confirmEmailChange(account.id(), fixture.mails.lastCodeTo(MOVED),
            FlowFixture.LOCALE));

        Publishers.await(fixture.identifierChanges.reportEmailChange(fixture.mails.lastCodeTo(account.email())));

        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).email()).isEqualTo(account.email());
        assertThat(Publishers.failureOf(fixture.base.families.refresh(pair.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers
            .failureOf(fixture.identifierChanges.reportEmailChange(fixture.mails.lastCodeTo(account.email()))))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void changeToAnAddressOfAnotherAccountMailsItsOwnerAndChangesNothing() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final Account owner = fixture.base.account("address-owner", AccountStatus.ACTIVE);
        final TokenResponse pair = fixture.base.signInAs(account.username());

        final Throwable outcome = Publishers.failureOf(fixture.identifierChanges.requestEmailChange(account.id(),
            claims(fixture, pair), AccountFixture.PASSWORD, owner.email(), FlowFixture.LOCALE));

        assertThat(outcome).isNull();
        assertThat(fixture.mails.to(owner.email())).hasSize(1);
        assertThat(fixture.mails.last(owner.email()).subject()).isEqualTo("Your email address is already registered");
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).email()).isEqualTo(account.email());
        assertThat(fixture.oneTimeTokens.all()).isEmpty();
    }

    @Test
    void shouldRefuseMalformedOrUnchangedAddress() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final TokenResponse pair = fixture.base.signInAs(account.username());

        assertThat(Publishers.failureOf(fixture.identifierChanges.requestEmailChange(account.id(),
            claims(fixture, pair), AccountFixture.PASSWORD, "nonsense", FlowFixture.LOCALE)))
            .isInstanceOf(InvalidAccountRequestException.class);
        assertThat(
            Publishers.failureOf(fixture.identifierChanges.requestEmailChange(account.id(), claims(fixture, pair),
                AccountFixture.PASSWORD, account.email().toUpperCase(java.util.Locale.ROOT), FlowFixture.LOCALE)))
            .isInstanceOf(InvalidAccountRequestException.class);
    }

    @Test
    void shouldStopTheResetCodesMailedToTheOldAddressOnceTheAddressMoves() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = signedUp(fixture);
        final TokenResponse pair = fixture.base.signInAs(account.username());
        Publishers.await(fixture.recovery.forgot(account.email(), FlowFixture.LOCALE));
        final String resetCode = fixture.mails.lastCodeTo(account.email());
        Publishers.await(fixture.identifierChanges.requestEmailChange(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, MOVED, FlowFixture.LOCALE));

        Publishers.await(fixture.identifierChanges.confirmEmailChange(account.id(), fixture.mails.lastCodeTo(MOVED),
            FlowFixture.LOCALE));

        assertThat(
            Publishers.failureOf(fixture.recovery.reset(resetCode, FlowFixture.NEW_PASSWORD, FlowFixture.LOCALE)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
        assertThat(Publishers
            .failureOf(fixture.base.signIn.signIn(new SignInRequest(account.username(), FlowFixture.NEW_PASSWORD))))
            .isInstanceOf(SignInRefusedException.class);
    }
}
