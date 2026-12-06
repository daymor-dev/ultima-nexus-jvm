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
import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** The broker's connected-identity routes over the module's links. */
class AccountFederatedConnectorTest {

    /** An account id that is not one. */
    private static final String NOT_AN_ID = "not-a-uuid";

    /** A provider. */
    private static final String GOOGLE = "google";

    /** Another provider. */
    private static final String GITHUB = "github";

    /** The subject of the identity at the first provider. */
    private static final String SUBJECT = "1084417";

    private static AccountFederatedConnector connector(final FlowFixture fixture) {

        return new AccountFederatedConnector(fixture.base.accounts, fixture.links, fixture.base.clock,
            fixture.base.events);
    }

    private static FederatedIdentity identity(final String provider, final String subject) {

        return new FederatedIdentity(provider, subject, null, false, null, Map.of());
    }

    private static FederatedConnectOutcome connect(
        final FlowFixture fixture, final Account account, final FederatedIdentity identity) {

        return Publishers.await(connector(fixture).connect(account.id().toString(), identity));
    }

    private static List<ConnectedIdentity> connected(final FlowFixture fixture, final String accountId) {

        return ReactorFlow.toFlux(connector(fixture).connected(accountId)).collectList().block();
    }

    private static Account withoutPassword(final FlowFixture fixture) {

        return fixture.base.accounts.put(new Account(UUID.randomUUID(), "federated-person", "fed@example.org",
            AccountStatus.ACTIVE, null, Set.of("USER"), fixture.base.clock.instant()));
    }

    @Test
    void shouldConnectAnIdentityAndListItWithSubjectAndDate() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final Instant now = fixture.base.clock.instant();

        assertThat(connect(fixture, account, identity(GOOGLE, SUBJECT))).isEqualTo(FederatedConnectOutcome.CONNECTED);

        assertThat(connected(fixture, account.id().toString()))
            .containsExactly(new ConnectedIdentity(GOOGLE, SUBJECT, null, now));
    }

    @Test
    void shouldMailNobodyForLinkTheSignedInOwnerMadeButPublishTheEventForTheApplication() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();

        connect(fixture, account, identity(GOOGLE, SUBJECT));

        assertThat(fixture.mails.all()).as("the owner made this link while signed in, so the module sends no notice")
            .isEmpty();
        assertThat(fixture.base.events.all()).extracting(AccountEvent::type)
            .contains(AccountEventType.FEDERATED_LINKED);
    }

    @Test
    void shouldPublishTheOwnerAsOriginOfTheLinkAndOfTheRemoval() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();

        connect(fixture, account, identity(GOOGLE, SUBJECT));
        Publishers.await(connector(fixture).disconnect(account.id().toString(), GOOGLE));

        assertThat(fixture.base.events.all())
            .filteredOn(event -> event.type() == AccountEventType.FEDERATED_LINKED
                || event.type() == AccountEventType.FEDERATED_UNLINKED)
            .extracting(AccountEvent::type, AccountEvent::origin)
            .containsExactly(tuple(AccountEventType.FEDERATED_LINKED, AccountEventOrigin.OWNER),
                tuple(AccountEventType.FEDERATED_UNLINKED, AccountEventOrigin.OWNER));
    }

    @Test
    void shouldAnswerConnectedAgainForTheSameIdentityOfTheSameAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        connect(fixture, account, identity(GOOGLE, SUBJECT));

        assertThat(connect(fixture, account, identity(GOOGLE, SUBJECT))).isEqualTo(FederatedConnectOutcome.CONNECTED);
        assertThat(connected(fixture, account.id().toString())).hasSize(1);
    }

    @Test
    void shouldRefuseIdentityAnotherAccountHoldsAndProviderTheAccountHasAlready() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final Account other = fixture.base.account("other-person", AccountStatus.ACTIVE);
        connect(fixture, other, identity(GOOGLE, SUBJECT));
        connect(fixture, account, identity(GITHUB, "42"));

        assertThat(connect(fixture, account, identity(GOOGLE, SUBJECT))).isEqualTo(FederatedConnectOutcome.TAKEN);
        assertThat(connect(fixture, account, identity(GITHUB, "43"))).isEqualTo(FederatedConnectOutcome.TAKEN);
        assertThat(connected(fixture, account.id().toString())).hasSize(1);
    }

    @Test
    void shouldRefuseAccountThatMayNotSignInAndIdThatIsNotOne() {

        final FlowFixture fixture = new FlowFixture();
        final Account pending = fixture.base.account("pending-person", AccountStatus.PENDING);

        assertThat(connect(fixture, pending, identity(GOOGLE, SUBJECT))).isEqualTo(FederatedConnectOutcome.REFUSED);
        assertThat(Publishers.await(connector(fixture).connect(NOT_AN_ID, identity(GOOGLE, SUBJECT))))
            .isEqualTo(FederatedConnectOutcome.REFUSED);
        assertThat(connected(fixture, NOT_AN_ID)).isEmpty();
    }

    @Test
    void shouldDisconnectWhilePasswordIsTheOtherWayInAndReportAbsence() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        connect(fixture, account, identity(GOOGLE, SUBJECT));
        final String id = account.id().toString();

        assertThat(Publishers.await(connector(fixture).disconnect(id, GITHUB)))
            .isEqualTo(FederatedDisconnectOutcome.NOT_CONNECTED);
        assertThat(Publishers.await(connector(fixture).disconnect(id, GOOGLE)))
            .isEqualTo(FederatedDisconnectOutcome.DISCONNECTED);
        assertThat(connected(fixture, id)).isEmpty();
    }

    @Test
    void shouldKeepLastWayInOfPasswordlessAccount() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = withoutPassword(fixture);
        connect(fixture, account, identity(GOOGLE, SUBJECT));

        assertThat(Publishers.await(connector(fixture).disconnect(account.id().toString(), GOOGLE)))
            .isEqualTo(FederatedDisconnectOutcome.REFUSED);
        assertThat(connected(fixture, account.id().toString())).hasSize(1);
    }

    @Test
    void shouldGiveTheBlockingStackTheSameAnswers() {

        final FlowFixture fixture = new FlowFixture();
        final Account account = fixture.base.activeAccount();
        final FederatedConnector blocking = connector(fixture).blocking();
        final String id = account.id().toString();

        assertThat(blocking.connect(id, identity(GOOGLE, SUBJECT))).isEqualTo(FederatedConnectOutcome.CONNECTED);
        assertThat(blocking.connected(id)).extracting(ConnectedIdentity::provider).containsExactly(GOOGLE);
        assertThat(blocking.disconnect(id, GOOGLE)).isEqualTo(FederatedDisconnectOutcome.DISCONNECTED);
        assertThat(blocking.connected(id)).isEmpty();
    }
}
