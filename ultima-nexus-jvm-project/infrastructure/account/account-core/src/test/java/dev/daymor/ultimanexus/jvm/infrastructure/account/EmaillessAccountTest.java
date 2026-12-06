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

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.EmailRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;

import static org.assertj.core.api.Assertions.assertThat;

/** What an account made without an address can and cannot do, and how it gets one. */
class EmaillessAccountTest {

    /** The address added later. */
    private static final String ADDED = "added@example.org";

    private static FlowFixture fixture() {

        return new FlowFixture(new AccountPolicy() {

            @Override
            public boolean emaillessFederatedAllowed() {

                return true;
            }
        });
    }

    private static Account emailless(final FlowFixture fixture) {

        final LinkedAccount linked = Publishers
            .await(fixture.linkPolicy.link(new FederatedIdentity("github", "42", null, false, "Hidden", Map.of())));

        return Publishers.await(fixture.base.accounts.findById(UUID.fromString(linked.principal().id())));
    }

    private static Map<String, Object> claims(final FlowFixture fixture, final Account account) {

        final TokenResponse pair = Publishers.await(fixture.base.families.open(account));

        return fixture.base.decode(pair.accessToken()).getClaims();
    }

    @Test
    void shouldShowAsEmailless() {

        final Account account = emailless(fixture());

        assertThat(account.emailless()).isTrue();
        assertThat(
            new AccountProfile(account.id(), account.username(), null, false, false, account.roles(), null).emailless())
            .isTrue();
    }

    @Test
    void shouldRefuseMailDependentPasswordChangeWithTypedError() {

        final FlowFixture fixture = fixture();
        final Account account = emailless(fixture);

        assertThat(Publishers.failureOf(fixture.passwordChanges.requestCode(account.id(), FlowFixture.LOCALE)))
            .isInstanceOf(EmailRequiredException.class);
        assertThat(fixture.mails.all()).isEmpty();
    }

    @Test
    void shouldHaveNoPasswordResetPathAndSendNoMail() {

        final FlowFixture fixture = fixture();
        final Account account = emailless(fixture);

        assertThat(Publishers.failureOf(fixture.recovery.forgot("hidden@example.org", FlowFixture.LOCALE))).isNull();
        assertThat(fixture.mails.all()).isEmpty();
        assertThat(account.hasPassword()).isFalse();
    }

    @Test
    void shouldGainVerifiedAddressThroughChangeAddressFlowAfterRecentSignIn() {

        final FlowFixture fixture = fixture();
        final Account account = emailless(fixture);

        Publishers.await(fixture.identifierChanges.requestEmailChange(account.id(), claims(fixture, account), null,
            ADDED, FlowFixture.LOCALE));
        assertThat(Publishers.await(fixture.base.accounts.findById(account.id())).emailless()).isTrue();
        Publishers.await(fixture.identifierChanges.confirmEmailChange(account.id(), fixture.mails.lastCodeTo(ADDED),
            FlowFixture.LOCALE));

        final Account upgraded = Publishers.await(fixture.base.accounts.findById(account.id()));
        assertThat(upgraded.emailless()).isFalse();
        assertThat(upgraded.email()).isEqualTo(ADDED);
        assertThat(upgraded.emailVerifiedAt()).isNotNull();
        assertThat(fixture.mails.to(ADDED)).hasSize(1);
        assertThat(Publishers.failureOf(fixture.passwordChanges.requestCode(account.id(), FlowFixture.LOCALE)))
            .isNull();
    }
}
