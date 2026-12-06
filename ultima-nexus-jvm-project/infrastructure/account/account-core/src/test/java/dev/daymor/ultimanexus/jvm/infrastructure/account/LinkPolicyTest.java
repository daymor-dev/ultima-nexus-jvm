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
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;

import static org.assertj.core.api.Assertions.assertThat;

/** The federated link policy: one test for each of its four rules, and the takeover it exists to prevent. */
class LinkPolicyTest {

    /** The role the policy grants. */
    private static final String ROLE_LISTENER = "LISTENER";

    /** The provider of the tests. */
    private static final String PROVIDER = "google";

    /** The provider's subject of the tests. */
    private static final String SUBJECT = "1084417";

    /** The username of an account whose address nobody confirmed. */
    private static final String CLAIMED = "claimed-address";

    /** The reason of the second-sign-in assertions. */
    private static final String SECOND_SIGN_IN = "the second sign-in opens the same account through the link";

    private static FederatedIdentity identity(final String subject, final String email, final boolean verified) {

        return new FederatedIdentity(PROVIDER, subject, email, verified, "A Person", Map.of("locale", "en"));
    }

    private static LinkedAccount link(final FlowFixture fixture, final FederatedIdentity identity) {

        return Publishers.await(fixture.linkPolicy.link(identity));
    }

    @Test
    void linkedIdentityOpensOnlyItsAccountWhateverTheProviderNowSaysOfTheAddress() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();
        final Account other = fixture.base.account("another-person", AccountStatus.ACTIVE);
        Publishers.await(fixture.links.link(owner.id(), PROVIDER, PROVIDER + ":" + SUBJECT));

        final LinkedAccount opened = link(fixture, identity(SUBJECT, other.email(), true));

        assertThat(opened.principal().id()).isEqualTo(owner.id().toString());
        assertThat(opened.principal().name()).isEqualTo(owner.username());
        assertThat(opened.principal().roles()).containsExactly("USER");
        assertThat(opened.account(Account.class)).contains(owner);
        assertThat(Publishers.await(fixture.links.findAccount(PROVIDER + ":" + SUBJECT))).isEqualTo(owner.id());
    }

    @Test
    void shouldKeepLinkedButDisabledAccountClosed() {

        final FlowFixture fixture = new FlowFixture();
        final Account disabled = fixture.base.account("disabled-person", AccountStatus.DISABLED);
        Publishers.await(fixture.links.link(disabled.id(), PROVIDER, PROVIDER + ":" + SUBJECT));

        assertThat(link(fixture, identity(SUBJECT, disabled.email(), true))).isNull();
    }

    @Test
    void verifiedAddressLinksToTheActiveAccountThatHasConfirmedIt() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();

        final LinkedAccount opened = link(fixture, identity(SUBJECT, owner.email(), true));

        assertThat(opened.principal().id()).isEqualTo(owner.id().toString());
        assertThat(Publishers.await(fixture.links.findAccount(PROVIDER + ":" + SUBJECT))).isEqualTo(owner.id());
        assertThat(Publishers.await(fixture.links.providersOf(owner.id()))).containsExactly(PROVIDER);
        assertThat(Publishers.await(fixture.base.accounts.count())).isEqualTo(1L);
    }

    @Test
    void shouldNotLinkToAnAccountThatNeverConfirmedItsAddress() {

        final FlowFixture fixture = new FlowFixture();
        final Account claimed = fixture.base.account(CLAIMED, AccountStatus.ACTIVE);
        fixture.base.accounts.put(new Account(claimed.id(), claimed.username(), claimed.email(), claimed.status(),
            claimed.passwordHash(), claimed.roles(), null));
        final Account pending = fixture.base.account("pending-address", AccountStatus.PENDING);

        assertThat(link(fixture, identity(SUBJECT, claimed.email(), true))).isNull();
        assertThat(link(fixture, identity("2", pending.email(), true))).isNull();
        assertThat(Publishers.await(fixture.links.findAccount(PROVIDER + ":" + SUBJECT))).isNull();
    }

    @Test
    void verifiedUnknownAddressCreatesAnActiveAccountWithoutPassword() {

        final FlowFixture fixture = new FlowFixture(new AccountPolicy() {

            @Override
            public Set<String> defaultRoles() {

                return Set.of(ROLE_LISTENER);
            }
        });

        final LinkedAccount created = link(fixture, identity(SUBJECT, "Fresh.Person@example.org", true));

        final Account account = Publishers.await(fixture.base.accounts.findByEmail("fresh.person@example.org"));
        assertThat(created.principal().id()).isEqualTo(account.id().toString());
        assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.hasPassword()).isFalse();
        assertThat(account.emailVerifiedAt()).isNotNull();
        assertThat(account.roles()).containsExactly(ROLE_LISTENER);
        assertThat(account.username()).startsWith("Fresh.Person");
        assertThat(Publishers.await(fixture.links.findAccount(PROVIDER + ":" + SUBJECT))).isEqualTo(account.id());
        assertThat(link(fixture, identity(SUBJECT, "other@example.org", false)).principal().id()).as(SECOND_SIGN_IN)
            .isEqualTo(account.id().toString());
    }

    @Test
    void shouldGiveCreatedAccountAnotherNameWhenTheNameIsTaken() {

        final FlowFixture fixture = new FlowFixture();
        fixture.base.account("sam", AccountStatus.ACTIVE);

        final LinkedAccount created = link(fixture, identity(SUBJECT, "sam@elsewhere.org", true));

        assertThat(created.principal().name()).startsWith("sam-").isNotEqualTo("sam");
    }

    @Test
    void shouldNotCreateAccountsWhenRegistrationIsClosed() {

        final FlowFixture fixture = new FlowFixture(new AccountPolicy() {

            @Override
            public boolean registrationOpen() {

                return false;
            }
        });

        assertThat(link(fixture, identity(SUBJECT, "fresh@example.org", true))).isNull();
        assertThat(Publishers.await(fixture.base.accounts.count())).isZero();
    }

    @Test
    void unverifiedAddressNeverLinksOrCreates() {

        final FlowFixture fixture = new FlowFixture();
        final Account victim = fixture.base.activeAccount();

        assertThat(link(fixture, identity(SUBJECT, victim.email(), false)))
            .as("an attacker's provider account claims the victim's address without proving it")
            .isNull();
        assertThat(link(fixture, identity("2", "unknown@example.org", false))).isNull();
        assertThat(link(fixture, identity("3", null, true))).isNull();
        assertThat(link(fixture, identity("4", "  ", true))).isNull();
        assertThat(Publishers.await(fixture.links.findAccount(PROVIDER + ":" + SUBJECT))).isNull();
        assertThat(Publishers.await(fixture.base.accounts.count())).isEqualTo(1L);
    }

    @Test
    void shouldKeySubjectsOfDifferentProvidersApart() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();
        Publishers.await(fixture.links.link(owner.id(), PROVIDER, PROVIDER + ":" + SUBJECT));

        final FederatedIdentity sameSubjectElsewhere
            = new FederatedIdentity("github", SUBJECT, null, false, null, Map.of());

        assertThat(Publishers.await(fixture.linkPolicy.link(sameSubjectElsewhere))).isNull();
    }

    @Test
    void shouldAnswerNullToTheBlockingStackWhenRefusing() {

        final FlowFixture fixture = new FlowFixture();
        final Account owner = fixture.base.activeAccount();

        assertThat(fixture.linkPolicy.blocking().link(identity(SUBJECT, owner.email(), false))).isNull();
        assertThat(fixture.linkPolicy.blocking().link(identity(SUBJECT, owner.email(), true)).principal().id())
            .isEqualTo(owner.id().toString());
    }

    private static FlowFixture optIn() {

        return new FlowFixture(new AccountPolicy() {

            @Override
            public boolean emaillessFederatedAllowed() {

                return true;
            }
        });
    }

    @Test
    void shouldRefuseByDefaultIdentityWithoutVerifiedAddress() {

        final FlowFixture fixture = new FlowFixture();

        assertThat(new AccountPolicy() {}.emaillessFederatedAllowed()).isFalse();
        assertThat(link(fixture, identity(SUBJECT, null, false))).isNull();
        assertThat(Publishers.await(fixture.base.accounts.count())).isZero();
    }

    @Test
    void optInCreatesAnEmaillessAccountForAnIdentityWithNoAddress() {

        final FlowFixture fixture = optIn();

        final LinkedAccount created = link(fixture, identity(SUBJECT, null, false));

        final Account account
            = Publishers.await(fixture.base.accounts.findById(UUID.fromString(created.principal().id())));
        assertThat(account.emailless()).isTrue();
        assertThat(account.emailVerifiedAt()).isNull();
        assertThat(account.hasPassword()).isFalse();
        assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(Publishers.await(fixture.links.findAccount(PROVIDER + ":" + SUBJECT))).isEqualTo(account.id());
        assertThat(link(fixture, identity(SUBJECT, null, false)).principal().id()).as(SECOND_SIGN_IN)
            .isEqualTo(account.id().toString());
        assertThat(Publishers.await(fixture.base.accounts.count())).isEqualTo(1L);
    }

    @Test
    void optInNeverMatchesAnUnverifiedAddressToAnExistingAccount() {

        final FlowFixture fixture = optIn();
        final Account victim = fixture.base.activeAccount();

        final LinkedAccount attacker = link(fixture, identity(SUBJECT, victim.email(), false));

        assertThat(attacker.principal().id()).as("a new account, never the victim's")
            .isNotEqualTo(victim.id().toString());
        assertThat(Publishers.await(fixture.links.providersOf(victim.id()))).isEmpty();
        assertThat(Publishers.await(fixture.links.findAccount(PROVIDER + ":" + SUBJECT))).isNotEqualTo(victim.id());
        final Account stored
            = Publishers.await(fixture.base.accounts.findById(UUID.fromString(attacker.principal().id())));
        assertThat(stored.email()).as("the unverified address is not stored either").isNull();
        assertThat(Publishers.await(fixture.base.accounts.findByEmail(victim.email())).id()).isEqualTo(victim.id());
        assertThat(Publishers.await(fixture.base.accounts.count())).isEqualTo(2L);
    }

    @Test
    void optInKeepsTheVerifiedAddressRulesAndTheClosedRegistration() {

        final FlowFixture fixture = optIn();
        final Account owner = fixture.base.activeAccount();
        final Account claimed = fixture.base.account(CLAIMED, AccountStatus.ACTIVE);
        fixture.base.accounts.put(new Account(claimed.id(), claimed.username(), claimed.email(), claimed.status(),
            claimed.passwordHash(), claimed.roles(), null));

        assertThat(link(fixture, identity(SUBJECT, owner.email(), true)).principal().id())
            .isEqualTo(owner.id().toString());
        assertThat(link(fixture, identity("2", claimed.email(), true)))
            .as("a verified address held unconfirmed is refused, not turned into an emailless account")
            .isNull();

        final FlowFixture closed = new FlowFixture(new AccountPolicy() {

            @Override
            public boolean emaillessFederatedAllowed() {

                return true;
            }

            @Override
            public boolean registrationOpen() {

                return false;
            }
        });
        assertThat(link(closed, identity(SUBJECT, null, false))).isNull();
    }
}
