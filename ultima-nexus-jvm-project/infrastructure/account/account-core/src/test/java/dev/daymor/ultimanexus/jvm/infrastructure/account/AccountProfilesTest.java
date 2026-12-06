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
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** What the profile says about a change of address that waits for its code. */
class AccountProfilesTest {

    /** The address the account asks to move to. */
    private static final String MOVED = "moved@example.org";

    /** A second address asked for before the first was confirmed. */
    private static final String MOVED_AGAIN = "moved-again@example.org";

    private static Map<String, Object> claims(final FlowFixture fixture, final TokenResponse pair) {

        return fixture.base.decode(pair.accessToken()).getClaims();
    }

    private static AccountProfile profileOf(final FlowFixture fixture, final Account account) {

        return Publishers.await(new AccountProfiles(fixture.base.accounts, fixture.codes).of(account.id()));
    }

    private static void ask(final FlowFixture fixture, final Account account, final String address) {

        final TokenResponse pair = fixture.base.signInAs(account.username());

        Publishers.await(fixture.identifierChanges.requestEmailChange(account.id(), claims(fixture, pair),
            AccountFixture.PASSWORD, address, FlowFixture.LOCALE));
    }

    @Test
    void shouldShowNoPendingAddressWhenNoChangeWasAsked() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();

        final AccountProfile profile = profileOf(fixture, account);

        assertThat(profile.pendingEmail()).isNull();
        assertThat(profile.email()).isEqualTo(account.email());
    }

    @Test
    void shouldShowTheAddressAwaitingItsCodeAndWhenTheCodeStopsWorking() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();

        ask(fixture, account, MOVED);

        final AccountProfile profile = profileOf(fixture, account);
        assertThat(profile.pendingEmail()).isEqualTo(new AccountProfile.PendingEmail(MOVED,
            fixture.base.clock.instant().plus(fixture.codes.lifetimeOf(OneTimePurpose.EMAIL_CHANGE))));
        assertThat(profile.email()).as("the address in force does not move before the code").isEqualTo(account.email());
    }

    @Test
    void shouldShowOnlyTheLatestAddressAsked() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        ask(fixture, account, MOVED);

        ask(fixture, account, MOVED_AGAIN);

        assertThat(profileOf(fixture, account).pendingEmail().address()).isEqualTo(MOVED_AGAIN);
    }

    @Test
    void shouldShowNoPendingAddressOnceItIsConfirmed() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        ask(fixture, account, MOVED);

        Publishers.await(fixture.identifierChanges.confirmEmailChange(account.id(), fixture.mails.lastCodeTo(MOVED),
            FlowFixture.LOCALE));

        final AccountProfile profile = profileOf(fixture, account);
        assertThat(profile.pendingEmail()).isNull();
        assertThat(profile.email()).isEqualTo(MOVED);
    }

    @Test
    void shouldShowNoPendingAddressOnceItsCodeExpired() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        ask(fixture, account, MOVED);

        fixture.base.clock.advance(fixture.codes.lifetimeOf(OneTimePurpose.EMAIL_CHANGE).plus(Duration.ofSeconds(1)));

        assertThat(profileOf(fixture, account).pendingEmail()).isNull();
    }

    @Test
    void shouldNeverShowTheAddressAskedByAnotherAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final Account other = fixture.base.account("other-person", AccountStatus.ACTIVE);
        ask(fixture, other, MOVED);

        assertThat(profileOf(fixture, account).pendingEmail()).isNull();
        assertThat(profileOf(fixture, other).pendingEmail().address()).isEqualTo(MOVED);
    }
}
