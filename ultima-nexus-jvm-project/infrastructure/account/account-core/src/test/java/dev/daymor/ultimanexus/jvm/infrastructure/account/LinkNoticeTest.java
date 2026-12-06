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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventOrigin;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;

import static org.assertj.core.api.Assertions.assertThat;

/** The notice to the holder of an address when a provider is linked to its account because it vouched for it. */
class LinkNoticeTest {

    /** The provider of the tests. */
    private static final String PROVIDER = "google";

    /** The provider's subject of the tests. */
    private static final String SUBJECT = "1084417";

    /** The address of an account nobody holds. */
    private static final String FRESH = "fresh.person@example.org";

    private static FederatedIdentity identity(final String subject, final String email, final boolean verified) {

        return new FederatedIdentity(PROVIDER, subject, email, verified, "A Person", Map.of("locale", "en"));
    }

    private static LinkedAccount link(final FlowFixture fixture, final FederatedIdentity identity) {

        return Publishers.await(fixture.linkPolicy.link(identity));
    }

    @Test
    void shouldTellTheHolderOfTheAddressThatProviderWasLinkedWithoutNamingIt() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();

        link(fixture, identity(SUBJECT, owner.email(), true));

        assertThat(fixture.mails.all()).hasSize(1);
        final Notification notice = fixture.mails.last(owner.email());
        assertThat(notice.subject()).isEqualTo("A sign-in provider was linked to your account");
        assertThat(notice.textBody()).doesNotContain(PROVIDER).doesNotContain(SUBJECT);
        assertThat(fixture.mails.codeIsIn(notice)).isFalse();
    }

    @Test
    void shouldPublishTheSignInAsOriginOfEveryLinkMadeBySignIn() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();

        link(fixture, identity(SUBJECT, owner.email(), true));
        link(fixture, identity("2", FRESH, true));

        assertThat(fixture.base.events.all()).filteredOn(event -> event.type() == AccountEventType.FEDERATED_LINKED)
            .extracting(AccountEvent::origin)
            .containsExactly(AccountEventOrigin.SIGN_IN, AccountEventOrigin.SIGN_IN);
    }

    @Test
    void shouldSendNoLinkNoticeWhenTheIdentityWasLinkedBeforeOrTheAccountIsNew() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();
        link(fixture, identity(SUBJECT, owner.email(), true));
        fixture.mails.clear();

        link(fixture, identity(SUBJECT, owner.email(), true));
        link(fixture, identity("2", FRESH, true));

        assertThat(fixture.mails.all()).isEmpty();
    }

    @Test
    void shouldNotMailAnyoneWhenTheAddressIsOnlyClaimed() {

        final FlowFixture fixture = new FlowFixture();
        final Account victim = fixture.base.activeAccount();

        link(fixture, identity(SUBJECT, victim.email(), false));

        assertThat(fixture.mails.all()).isEmpty();
    }

    @Test
    void shouldLinkEvenWhenTheNoticeCannotBeSent() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();
        fixture.mails.failDelivery();
        final List<Throwable> unnoticed = new ArrayList<>();
        final FlowSupport support
            = new FlowSupport(fixture.codes, new AccountMailer(new EnglishAccountMailComposer(), fixture.mails),
                work -> unnoticed.add(Publishers.failureOf(work)), fixture.base.clock, fixture.base.events);
        final FederatedLinkPolicy policy
            = new FederatedLinkPolicy(fixture.base.accounts, fixture.links, new AccountPolicy() {}, support);

        final LinkedAccount opened = Publishers.await(policy.link(identity(SUBJECT, owner.email(), true)));

        assertThat(unnoticed).hasSize(1).first().isInstanceOf(IllegalStateException.class);
        assertThat(opened.principal().id()).isEqualTo(owner.id().toString());
        assertThat(Publishers.await(fixture.links.findAccount(PROVIDER + ":" + SUBJECT))).isEqualTo(owner.id());
    }
}
