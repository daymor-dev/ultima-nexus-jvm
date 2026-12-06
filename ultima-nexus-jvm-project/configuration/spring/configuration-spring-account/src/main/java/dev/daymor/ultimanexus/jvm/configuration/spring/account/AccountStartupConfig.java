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

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountBootstrap;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordHashing;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Creates the first administrator at start-up, once the database is initialized.
 *
 * <p>
 * The bootstrap reads the account table (it counts the accounts), so it runs only after the migration tool has
 * created the table; started earlier it would fail on a fresh database. Its configuration is checked first and
 * without the database: a username or a password that breaks the rules every other account is held to stops the
 * start naming the rule, never the password. The wait is bounded by {@code ultima-nexus.account.bootstrap.timeout}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountStartupConfig {

    /**
     * The bootstrap, with its configuration already checked.
     *
     * @param  directory      the accounts.
     * @param  hashing        hashes the administrator's password.
     * @param  passwordPolicy judges the administrator's password.
     * @param  accountPolicy  names the administrator.
     * @param  clock          the clock.
     * @param  events         the application's listener.
     * @return                the bootstrap.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountBootstrap ultimaNexusAccountBootstrap(
        final AccountDirectory directory, final PasswordHashing hashing, final PasswordPolicy passwordPolicy,
        final AccountPolicy accountPolicy, final ObjectProvider<Clock> clock, final AccountEvents events) {

        final AccountBootstrap bootstrap = new AccountBootstrap(directory, hashing, passwordPolicy, accountPolicy,
            clock.getIfAvailable(Clock::systemUTC), events);
        bootstrap.validate();
        return bootstrap;
    }

    /**
     * Runs the bootstrap once the database is initialized.
     *
     * @param  bootstrap  the bootstrap.
     * @param  properties the module's properties, for the wait.
     * @return            what the start-up did.
     */
    @Bean
    @DependsOnDatabaseInitialization
    AccountBootstrapOutcome
        ultimaNexusAccountBootstrapOutcome(final AccountBootstrap bootstrap, final AccountProperties properties) {

        final Duration timeout = properties.bootstrap().timeout();

        try {

            return new AccountBootstrapOutcome(Boolean.TRUE.equals(ReactorFlow.toMono(bootstrap.run()).block(timeout)));
        } catch (final IllegalStateException unfinished) {

            throw AccountRequirements.invalid(AccountProperties.PREFIX + ".bootstrap.timeout",
                "the bootstrap administrator was not created within " + timeout + " (" + unfinished.getMessage() + ")",
                unfinished);
        }
    }
}
