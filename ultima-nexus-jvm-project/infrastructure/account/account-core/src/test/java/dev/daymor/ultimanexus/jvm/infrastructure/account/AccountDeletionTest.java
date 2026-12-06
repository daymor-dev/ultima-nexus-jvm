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
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Deleting an account removes the account, its sessions, its codes, its links and what the application owns. */
class AccountDeletionTest {

    /** The key of the first link. */
    private static final String KEY_ONE = "google:1";

    /** The key of the second link. */
    private static final String KEY_TWO = "google:2";

    /** The provider of the links. */
    private static final String PROVIDER = "google";

    /** The step-up window plus a second, in seconds. */
    private static final long PAST_WINDOW_SECONDS = 301;

    @Test
    void shouldDeleteEverythingHeldAboutTheAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());
        Publishers.await(fixture.recovery.forgot(account.email(), FlowFixture.LOCALE));
        Publishers.await(fixture.links.link(account.id(), PROVIDER, KEY_ONE));
        final Account bystander = fixture.base.account("bystander",
            dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus.ACTIVE);
        Publishers.await(fixture.links.link(bystander.id(), PROVIDER, KEY_TWO));

        Publishers.await(fixture.deletion.delete(account.id(), fixture.base.decode(pair.accessToken()).getClaims(),
            AccountFixture.PASSWORD));

        assertThat(Publishers.await(fixture.base.accounts.findById(account.id()))).isNull();
        assertThat(fixture.doubles.erasure.all()).containsExactly(account.id());
        assertThat(fixture.base.tokens.all()).noneMatch(token -> token.accountId().equals(account.id()));
        assertThat(fixture.oneTimeTokens.all()).noneMatch(token -> token.accountId().equals(account.id()));
        assertThat(Publishers.await(fixture.links.findAccount(KEY_ONE))).isNull();
        assertThat(Publishers.await(fixture.links.findAccount(KEY_TWO))).isEqualTo(bystander.id());
        assertThat(Publishers.await(fixture.base.accounts.findById(bystander.id()))).isNotNull();
        assertThat(Publishers.failureOf(fixture.base.families.refresh(pair.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(Publishers.await(fixture.base.check.accepts(fixture.base.decode(pair.accessToken()).getClaims())))
            .isFalse();
    }

    @Test
    void shouldDeleteNothingWhenThePasswordIsWrong() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());

        assertThat(Publishers.failureOf(fixture.deletion.delete(account.id(),
            fixture.base.decode(pair.accessToken()).getClaims(), AccountFixture.WRONG_PASSWORD)))
            .isInstanceOf(SignInRefusedException.class);

        assertThat(Publishers.await(fixture.base.accounts.findById(account.id()))).isNotNull();
        assertThat(fixture.doubles.erasure.all()).isEmpty();
    }

    @Test
    void shouldAcceptRecentSignInInPlaceOfThePasswordAndRefuseStaleOne() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());
        fixture.base.clock.advance(Duration.ofSeconds(PAST_WINDOW_SECONDS));

        assertThat(Publishers.failureOf(
            fixture.deletion.delete(account.id(), fixture.base.decode(pair.accessToken()).getClaims(), null)))
            .isInstanceOf(StepUpRequiredException.class);
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id()))).isNotNull();

        final TokenResponse fresh = fixture.base.signInAs(account.username());
        Publishers
            .await(fixture.deletion.delete(account.id(), fixture.base.decode(fresh.accessToken()).getClaims(), null));
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id()))).isNull();
    }

    @Test
    void shouldLeaveTheAccountAndItsSessionsWhenTheErasureFails() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final TokenResponse pair = fixture.base.signInAs(account.username());
        fixture.doubles.erasure.failFromNowOn();

        assertThat(Publishers.failureOf(fixture.deletion.delete(account.id(),
            fixture.base.decode(pair.accessToken()).getClaims(), AccountFixture.PASSWORD)))
            .isInstanceOf(IllegalStateException.class);

        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())))
            .as("the account row goes last, so the person can try again")
            .isNotNull();
        assertThat(Publishers.await(fixture.base.families.refresh(pair.refreshToken())))
            .as("the sessions end with the deletion, not before it, so a failure leaves the person signed in")
            .isNotNull();
    }
}
