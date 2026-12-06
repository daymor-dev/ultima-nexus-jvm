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
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventOrigin;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.LastSignInMethodException;
import dev.daymor.ultimanexus.jvm.application.contract.account.ProviderNotLinkedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** Which providers an account signs in with, and the one rule that decides whether a provider can go. */
class LinkedProvidersTest {

    /** A provider. */
    private static final String GOOGLE = "google";

    /** Another provider. */
    private static final String GITHUB = "github";

    /** The key of the first identity. */
    private static final String GOOGLE_KEY = "google:1084417";

    /** The key of the second identity. */
    private static final String GITHUB_KEY = "github:42";

    /** The step-up window plus a second, in seconds. */
    private static final long PAST_WINDOW_SECONDS = 301;

    private static Map<String, Object> claims(final FlowFixture fixture, final TokenResponse pair) {

        return fixture.base.decode(pair.accessToken()).getClaims();
    }

    private static LinkedProviders providers(final FlowFixture fixture) {

        final AccountMailer mailer = new AccountMailer(new EnglishAccountMailComposer(), fixture.mails);
        final FlowSupport support
            = new FlowSupport(fixture.codes, mailer, Publishers::await, fixture.base.clock, fixture.base.events);

        return new LinkedProviders(fixture.base.accounts, fixture.links,
            new Proof(fixture.base.families, fixture.base.signIn, fixture.base.stepUp), support);
    }

    private static Account withoutPassword(final FlowFixture fixture) {

        return fixture.base.accounts.put(new Account(UUID.randomUUID(), "federated-person", "fed@example.org",
            AccountStatus.ACTIVE, null, Set.of("USER"), fixture.base.clock.instant()));
    }

    private static TokenResponse open(final FlowFixture fixture, final Account account) {

        return Publishers.await(fixture.base.families.open(account));
    }

    private static List<ProviderLink> listed(final FlowFixture fixture, final Account account) {

        return Publishers.await(providers(fixture).of(account.id()));
    }

    private static Throwable removal(
        final FlowFixture fixture, final Account account, final TokenResponse pair, final String provider) {

        return Publishers.failureOf(providers(fixture).remove(account.id(), claims(fixture, pair), provider));
    }

    @Test
    void shouldListEachIdentityWithItsKeyAndDateOldestFirst() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        Publishers.await(fixture.links.link(account.id(), GOOGLE, GOOGLE_KEY));
        final Instant linkedGoogle = fixture.base.clock.instant();
        fixture.base.clock.advance(Duration.ofHours(1));
        Publishers.await(fixture.links.link(account.id(), GITHUB, GITHUB_KEY));

        final List<ProviderLink> links = listed(fixture, account);

        assertThat(links).extracting(ProviderLink::provider, ProviderLink::key)
            .containsExactly(tuple(GOOGLE, GOOGLE_KEY), tuple(GITHUB, GITHUB_KEY));
        assertThat(links.get(0).linkedAt()).isEqualTo(linkedGoogle);
        assertThat(links.get(1).linkedAt()).isEqualTo(linkedGoogle.plus(Duration.ofHours(1)));
    }

    @Test
    void shouldCountTwoIdentitiesAtOneProviderAsOneWayToSignIn() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = withoutPassword(fixture);
        Publishers.await(fixture.links.link(account.id(), GOOGLE, GOOGLE_KEY));
        Publishers.await(fixture.links.link(account.id(), GOOGLE, "google:second-identity"));

        assertThat(listed(fixture, account)).extracting(ProviderLink::removable).containsExactly(false, false);
        assertThat(removal(fixture, account, open(fixture, account), GOOGLE))
            .isInstanceOf(LastSignInMethodException.class);
    }

    @Test
    void shouldAllowRemovalWhenAccountHasPassword() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        Publishers.await(fixture.links.link(account.id(), GOOGLE, GOOGLE_KEY));

        assertThat(listed(fixture, account)).extracting(ProviderLink::removable).containsExactly(true);
    }

    @Test
    void shouldForbidRemovalOfOnlySignInWayOfPasswordlessAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = withoutPassword(fixture);
        Publishers.await(fixture.links.link(account.id(), GOOGLE, GOOGLE_KEY));

        assertThat(listed(fixture, account)).extracting(ProviderLink::removable).containsExactly(false);
        assertThat(removal(fixture, account, open(fixture, account), GOOGLE))
            .isInstanceOf(LastSignInMethodException.class);
        assertThat(Publishers.await(fixture.links.providersOf(account.id()))).containsExactly(GOOGLE);
    }

    @Test
    void shouldAllowRemovalOfOneOfTwoProvidersButNotTheLastOne() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = withoutPassword(fixture);
        Publishers.await(fixture.links.link(account.id(), GOOGLE, GOOGLE_KEY));
        Publishers.await(fixture.links.link(account.id(), GITHUB, GITHUB_KEY));
        final TokenResponse pair = open(fixture, account);

        assertThat(listed(fixture, account)).extracting(ProviderLink::removable).containsExactly(true, true);
        assertThat(removal(fixture, account, pair, GITHUB)).isNull();
        assertThat(listed(fixture, account)).extracting(ProviderLink::provider, ProviderLink::removable)
            .containsExactly(tuple(GOOGLE, false));
        assertThat(removal(fixture, account, pair, GOOGLE)).isInstanceOf(LastSignInMethodException.class);
    }

    @Test
    void shouldRemoveProviderAndRecordIt() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        Publishers.await(fixture.links.link(account.id(), GOOGLE, GOOGLE_KEY));
        final TokenResponse pair = fixture.base.signInAs(account.username());

        assertThat(removal(fixture, account, pair, GOOGLE)).isNull();

        assertThat(listed(fixture, account)).isEmpty();
        assertThat(Publishers.await(fixture.links.findAccount(GOOGLE_KEY))).isNull();
        assertThat(fixture.base.events.all()).extracting(AccountEvent::type)
            .contains(AccountEventType.FEDERATED_UNLINKED);
        assertThat(fixture.base.events.all()).filteredOn(event -> event.type() == AccountEventType.FEDERATED_UNLINKED)
            .extracting(AccountEvent::origin)
            .containsExactly(AccountEventOrigin.OWNER);
    }

    @Test
    void shouldAskRecentSignInBeforeRemoving() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        Publishers.await(fixture.links.link(account.id(), GOOGLE, GOOGLE_KEY));
        final TokenResponse pair = fixture.base.signInAs(account.username());
        fixture.base.clock.advance(Duration.ofSeconds(PAST_WINDOW_SECONDS));

        assertThat(removal(fixture, account, pair, GOOGLE)).isInstanceOf(StepUpRequiredException.class);
        assertThat(Publishers.await(fixture.links.providersOf(account.id()))).containsExactly(GOOGLE);
    }

    @Test
    void shouldRefuseProviderTheAccountDoesNotHave() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        Publishers.await(fixture.links.link(account.id(), GOOGLE, GOOGLE_KEY));
        final TokenResponse pair = fixture.base.signInAs(account.username());

        assertThat(removal(fixture, account, pair, GITHUB)).isInstanceOf(ProviderNotLinkedException.class);
        assertThat(Publishers.await(fixture.links.providersOf(account.id()))).containsExactly(GOOGLE);
    }

    @Test
    void shouldNeverRemoveTheProviderOfAnotherAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final Account other = fixture.base.account("other-person", AccountStatus.ACTIVE);
        Publishers.await(fixture.links.link(other.id(), GITHUB, GITHUB_KEY));
        final TokenResponse pair = fixture.base.signInAs(account.username());

        assertThat(removal(fixture, account, pair, GITHUB)).isInstanceOf(ProviderNotLinkedException.class);
        assertThat(Publishers.await(fixture.links.providersOf(other.id()))).containsExactly(GITHUB);
        assertThat(listed(fixture, account)).isEmpty();
    }

    @Test
    void shouldListNothingForAnAccountThatIsGone() {

        final FlowFixture fixture = new FlowFixture();

        assertThat(Publishers.await(providers(fixture).of(UUID.randomUUID()))).isNull();
    }
}
