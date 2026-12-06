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

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/** The application's guard decides before anything changes, and the whole deletion is one transaction. */
class AccountDeletionGuardTest {

    /** The stable code the test guard refuses under. */
    private static final String CODE = "last_administrator";

    /** What the refused caller is told. */
    private static final String MESSAGE = "The last administrator cannot be deleted.";

    /** The journal entry of the account lock. */
    private static final String LOCK = "lock:in";

    /** The journal entry of the first guard. */
    private static final String FIRST_BEFORE = "first:before:in";

    /** The journal entry of the erasure. */
    private static final String ERASE = "erase:in";

    /** What the failing hook says. */
    private static final String BROKEN = "the cleanup failed";

    @Test
    void shouldRefuseBeforeAnythingChangesAndLeaveThePersonSignedIn() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());
        fixture.doubles.first.refuseWith(new AccountDeletionRefusedException(CODE, MESSAGE));

        final Throwable failure = Publishers.failureOf(fixture.deletion.delete(account.id(),
            fixture.base.decode(pair.accessToken()).getClaims(), AccountFixture.PASSWORD));

        assertThat(failure).isInstanceOfSatisfying(AccountDeletionRefusedException.class, refused -> {

            assertThat(refused.getCode()).isEqualTo(CODE);
            assertThat(refused.getMessage()).isEqualTo(MESSAGE);
        });
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id()))).isNotNull();
        assertThat(fixture.doubles.erasure.all()).as("no erasure ran").isEmpty();
        assertThat(Publishers.await(fixture.base.families.refresh(pair.refreshToken())))
            .as("the refusal did not end the session")
            .isNotNull();
        assertThat(Publishers.await(fixture.base.check.accepts(fixture.base.decode(pair.accessToken()).getClaims())))
            .as("the access token still works")
            .isTrue();
    }

    @Test
    void shouldAuditTheRefusalWithTheAccountIdentifierAndNothingElse() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());
        fixture.doubles.first.refuseWith(new AccountDeletionRefusedException(CODE, MESSAGE));

        Publishers.failureOf(fixture.deletion.delete(account.id(), fixture.base.decode(pair.accessToken()).getClaims(),
            AccountFixture.PASSWORD));

        final List<AccountEvent> refusals = fixture.base.events.all()
            .stream()
            .filter(event -> event.type() == AccountEventType.ACCOUNT_DELETION_REFUSED)
            .toList();
        assertThat(refusals).singleElement().satisfies(event -> assertThat(event.accountId()).isEqualTo(account.id()));
        assertThat(fixture.base.events.all()).noneMatch(event -> event.type() == AccountEventType.ACCOUNT_DELETED);
    }

    @Test
    void shouldRunTheLockTheGuardsTheErasureTheRowAndTheAfterHookInOneTransactionInThatOrder() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());

        Publishers.await(fixture.deletion.delete(account.id(), fixture.base.decode(pair.accessToken()).getClaims(),
            AccountFixture.PASSWORD));

        assertThat(fixture.doubles.journal).containsExactly(LOCK, FIRST_BEFORE, "second:before:in", ERASE, "row:in",
            "first:after:in", "second:after:in");
        assertThat(fixture.doubles.transaction.timesOpened()).isEqualTo(1);
        assertThat(fixture.doubles.transaction.isOpen()).isFalse();
    }

    @Test
    void shouldShowTheGuardTheLockedAccountWithItsRoles() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());

        Publishers.await(fixture.deletion.delete(account.id(), fixture.base.decode(pair.accessToken()).getClaims(),
            AccountFixture.PASSWORD));

        assertThat(fixture.doubles.first.shown()).singleElement().satisfies(shown -> {

            assertThat(shown.id()).isEqualTo(account.id());
            assertThat(shown.roles()).isEqualTo(account.roles());
        });
    }

    @Test
    void shouldAskTheNextGuardOnlyWhenThePreviousOneAgreed() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());
        fixture.doubles.first.refuseWith(new AccountDeletionRefusedException(CODE, MESSAGE));

        Publishers.failureOf(fixture.deletion.delete(account.id(), fixture.base.decode(pair.accessToken()).getClaims(),
            AccountFixture.PASSWORD));

        assertThat(fixture.doubles.journal).containsExactly(LOCK, FIRST_BEFORE);
    }

    @Test
    void shouldNotOpenTheTransactionWhenThePasswordIsWrong() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());

        final Throwable failure = Publishers.failureOf(fixture.deletion.delete(account.id(),
            fixture.base.decode(pair.accessToken()).getClaims(), AccountFixture.WRONG_PASSWORD));

        assertThat(failure).isInstanceOf(SignInRefusedException.class);
        assertThat(fixture.doubles.transaction.timesOpened()).as("the proof comes before the lock").isZero();
        assertThat(fixture.doubles.journal).isEmpty();
    }

    @Test
    void shouldFailTheDeletionAndPublishNothingWhenTheAfterHookFails() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());
        fixture.doubles.second.failAfterWith(new IllegalStateException(BROKEN));

        final Throwable failure = Publishers.failureOf(fixture.deletion.delete(account.id(),
            fixture.base.decode(pair.accessToken()).getClaims(), AccountFixture.PASSWORD));

        assertThat(failure).isInstanceOf(IllegalStateException.class).hasMessage(BROKEN);
        assertThat(fixture.base.events.all()).as("a deletion that rolls back is not announced")
            .noneMatch(event -> event.type() == AccountEventType.ACCOUNT_DELETED);
    }

    @Test
    void shouldConsultNoGuardForAnAccountThatAnotherRequestDeletedAfterTheProof() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());
        final AccountDirectory vanishing = new DelegatingDirectory(fixture.base.accounts) {

            @Override
            public Flow.Publisher<Account> lockForDeletion(final UUID id) {

                return ReactorFlow.toFlow(Mono.empty());
            }
        };
        final AccountDeletion deletion = new AccountDeletion(vanishing,
            new AccountDeletion.Leftovers(fixture.base.tokens, fixture.base.sessions, fixture.base.states,
                fixture.oneTimeTokens, fixture.links),
            new Proof(fixture.base.families, fixture.base.signIn, fixture.base.stepUp), fixture.doubles.participation(),
            fixture.base.check,
            new FlowSupport(fixture.codes, new AccountMailer(new EnglishAccountMailComposer(), fixture.mails),
                Publishers::await, fixture.base.clock, fixture.base.events));

        Publishers.await(deletion.delete(account.id(), fixture.base.decode(pair.accessToken()).getClaims(),
            AccountFixture.PASSWORD));

        assertThat(fixture.doubles.journal).as("no guard to ask and nothing to clean up").containsExactly(ERASE);
    }
}
