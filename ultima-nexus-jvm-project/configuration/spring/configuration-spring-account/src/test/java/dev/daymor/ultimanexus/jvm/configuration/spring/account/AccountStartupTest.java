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

package dev.daymor.ultimanexus.jvm.configuration.spring.account;

import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.assertj.AssertableReactiveWebApplicationContext;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests what the account module refuses at start-up, naming the missing piece (D16 the bootstrap runs once).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountStartupTest {

    /** The password a test administrator is given, long enough for the policy. */
    private static final String STRONG = "correct horse battery staple 42";

    /** The setting naming the administrator. */
    private static final String BOOTSTRAP_USER = "bootstrap.username=";

    /** The runner over the module. */
    private final ReactiveWebApplicationContextRunner runner = AccountFixtures.runner();

    private void withInfrastructure(
        final String[] properties, final Consumer<AssertableReactiveWebApplicationContext> check) {

        runner.withUserConfiguration(AccountFixtures.Infrastructure.class)
            .withPropertyValues(properties)
            .run(check::accept);
    }

    @Test
    void shouldFailNamingTheRateWhenTheLimitIsNotOne() {

        withInfrastructure(new String[] {
            AccountFixtures.ACCOUNT + "web.rate-limit.limit=often"
        }, context -> assertThat(context).hasFailed()
            .getFailure()
            .rootCause()
            .hasMessageContaining(AccountFixtures.ACCOUNT + "web.rate-limit.limit"));
    }

    @Test
    void shouldCreateTheFirstAdministratorOnceWhenThereAreNoAccounts() {

        runner.withUserConfiguration(AccountFixtures.Infrastructure.class, AccountFixtures.EmptyDirectory.class)
            .withPropertyValues(AccountFixtures.ACCOUNT + BOOTSTRAP_USER + AccountFixtures.ADMIN,
                AccountFixtures.ACCOUNT + "bootstrap.password=" + STRONG)
            .run(context -> assertThat(context.getBean(AccountBootstrapOutcome.class).created()).isTrue());
    }

    @Test
    void shouldCreateNoAdministratorWhenNoneIsConfigured() {

        withInfrastructure(new String[0],
            context -> assertThat(context.getBean(AccountBootstrapOutcome.class).created()).isFalse());
    }

    @Test
    void shouldRefuseToStartWithAnAdministratorPasswordThePolicyWouldRefuseForAnyoneElse() {

        runner.withUserConfiguration(AccountFixtures.Infrastructure.class, AccountFixtures.EmptyDirectory.class)
            .withPropertyValues(AccountFixtures.ACCOUNT + BOOTSTRAP_USER + AccountFixtures.ADMIN,
                AccountFixtures.ACCOUNT + "bootstrap.password=short")
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("bootstrap administrator's password")
                .message()
                .doesNotContain("short"));
    }

    @Test
    void shouldRefuseHashCostBelowTheOwaspMinimumNamingTheSetting() {

        withInfrastructure(new String[] {
            AccountFixtures.ACCOUNT + "hashing.memory-kib=1024"
        }, context -> assertThat(context).hasFailed()
            .getFailure()
            .hasStackTraceContaining(AccountFixtures.ACCOUNT + "hashing is not usable"));
    }

    @Test
    void shouldRefuseToStartWhenTheChainReadsTheRolesFromAnotherClaim() {

        withInfrastructure(new String[] {
            "ultima-nexus.security.filter-chain.jwt.roles-claim=groups"
        }, context -> assertThat(context).hasFailed()
            .getFailure()
            .rootCause()
            .hasMessageContaining("ultima-nexus.security.filter-chain.jwt.roles-claim"));
    }

    @Test
    void shouldFailNamingTheSigningSecretWhenNothingCanSignTheTokens() {

        runner.withUserConfiguration(AccountFixtures.NoEncoder.class)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("ultima-nexus.security.filter-chain.jwt.signing-secret"));
    }

    @Test
    void shouldFailNamingTheMailTransportWhenNoPortExists() {

        runner.withUserConfiguration(AccountFixtures.NoMail.class)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("ReactiveNotificationPort"));
    }

    @Test
    void shouldFailNamingTheDatabaseClientWhenThereIsNone() {

        runner.withUserConfiguration(AccountFixtures.NoDatabase.class)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("DatabaseClient"));
    }
}
