/*
 * Copyright (C) 2025 daymor.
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

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.BootstrapAdministrator;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Decision D16: the first administrator is created only while there are no accounts, active, without a mail, and the
 * password is never logged.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountBootstrapTest {

    /** The administrator's username. */
    private static final String ADMIN = "administrator";

    /** The role of an administrator. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** The role of everybody. */
    private static final String USER_ROLE = "USER";

    /** A password on the bundled blocklist. */
    private static final String COMMON_PASSWORD = "password1234567";

    /** The administrator's password. */
    private static final String ADMIN_PASSWORD = "zqmvkjwpthbyfrxdgn";

    private static AccountPolicy policy(final BootstrapAdministrator administrator) {

        return new AccountPolicy() {

            @Override
            public Optional<BootstrapAdministrator> bootstrapAdministrator() {

                return Optional.ofNullable(administrator);
            }
        };
    }

    private static BootstrapAdministrator administrator(final String password) {

        return new BootstrapAdministrator(ADMIN, "admin@example.org", password, Set.of(ADMIN_ROLE, USER_ROLE));
    }

    private static
        AccountBootstrap bootstrap(final AccountFixture fixture, final BootstrapAdministrator administrator) {

        return new AccountBootstrap(fixture.accounts, AccountFixture.sharedHashing(),
            PasswordPolicy.withBundledBlocklist(), policy(administrator), fixture.clock, fixture.events);
    }

    @Test
    void runsOnlyWhenEmpty() {

        final AccountFixture fixture = new AccountFixture();
        final AccountBootstrap bootstrap = bootstrap(fixture, administrator(ADMIN_PASSWORD));

        assertThat(Publishers.await(bootstrap.run())).isTrue();
        assertThat(Publishers.await(bootstrap.run())).as("a second start finds an account").isFalse();
        assertThat(fixture.accounts.size()).isEqualTo(1);
    }

    @Test
    void shouldNotRecreateTheAdministratorOnceAnotherAccountExists() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();

        assertThat(Publishers.await(bootstrap(fixture, administrator(ADMIN_PASSWORD)).run())).isFalse();
        assertThat(fixture.accounts.size()).isEqualTo(1);
    }

    @Test
    void shouldCreateAnActiveAdministratorThatSignsInWithoutMail() {

        final AccountFixture fixture = new AccountFixture();

        Publishers.await(bootstrap(fixture, administrator(ADMIN_PASSWORD)).run());

        final Account created = Publishers.await(fixture.accounts.findByUsername(ADMIN));
        assertThat(created.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(created.roles()).containsExactlyInAnyOrder(ADMIN_ROLE, USER_ROLE);
        assertThat(created.emailVerifiedAt()).isNotNull();
        assertThat(created.passwordHash()).startsWith("{argon2}").doesNotContain(ADMIN_PASSWORD);
        assertThat(AccountFixture.sharedHashing().matches(ADMIN_PASSWORD, created.passwordHash())).isTrue();
        assertThat(fixture.events.all()).extracting(AccountEvent::type)
            .containsExactly(AccountEventType.ADMINISTRATOR_BOOTSTRAPPED);
    }

    @Test
    void shouldDoNothingWhenNoAdministratorIsConfigured() {

        final AccountFixture fixture = new AccountFixture();

        assertThat(Publishers.await(bootstrap(fixture, null).run())).isFalse();
        assertThat(fixture.accounts.size()).isZero();
    }

    @Test
    void shouldFailStartUpForPasswordThePolicyRefusesWithoutNamingIt() {

        final AccountFixture fixture = new AccountFixture();
        final AccountBootstrap bootstrap = bootstrap(fixture, administrator(COMMON_PASSWORD));

        assertThatIllegalStateException().isThrownBy(bootstrap::validate)
            .withMessageContaining("policy")
            .satisfies(failure -> assertThat(failure.getMessage()).doesNotContain(COMMON_PASSWORD));
    }

    @Test
    void shouldFailStartUpForUsernameThePolicyRefuses() {

        final AccountFixture fixture = new AccountFixture();
        final BootstrapAdministrator shortName
            = new BootstrapAdministrator("ab", null, ADMIN_PASSWORD, Set.of(ADMIN_ROLE));

        assertThatIllegalStateException().isThrownBy(() -> bootstrap(fixture, shortName).validate())
            .withMessageContaining("username");
    }

    @Test
    void shouldAcceptAnAcceptableAdministrator() {

        bootstrap(new AccountFixture(), administrator(ADMIN_PASSWORD)).validate();
    }

    @Test
    void shouldTreatLosingRaceAsNotCreated() {

        final AccountFixture fixture = new AccountFixture();
        final Account taken = fixture.account(ADMIN, AccountStatus.ACTIVE);
        final AccountDirectory staleCount = new DelegatingDirectory(fixture.accounts) {

            @Override
            public Flow.Publisher<Long> count() {

                return ReactorFlow.toFlow(Mono.just(0L));
            }
        };
        final AccountBootstrap loser
            = new AccountBootstrap(staleCount, AccountFixture.sharedHashing(), PasswordPolicy.withBundledBlocklist(),
                policy(administrator(ADMIN_PASSWORD)), fixture.clock, fixture.events);

        assertThat(Publishers.await(loser.run())).isFalse();
        assertThat(fixture.accounts.size()).isEqualTo(1);
        assertThat(fixture.accounts.get(taken.id()).username()).isEqualTo(ADMIN);
    }

    @Test
    void shouldNeverPrintThePasswordOfTheAdministrator() {

        assertThat(administrator(ADMIN_PASSWORD).toString()).doesNotContain(ADMIN_PASSWORD).contains(ADMIN);
    }
}
