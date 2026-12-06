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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionOperations;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcAccountDirectory;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcFederatedLinks;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcOneTimeTokens;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcRefreshTokens;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcSignInSessions;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcSignInStates;

/**
 * The account stores of a servlet application, over its {@code JdbcClient}, which runs each call on the calling thread.
 *
 * <p>
 * Each store is declared only when the application declares none of its type, so an application that keeps its own
 * account entity declares an {@code AccountDirectory} and still gets the module's tables for the rest. The tables
 * come from the generated migration chain ({@code account} in {@code ultimanexus.migration.frameworkTables}); this
 * class never creates them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(afterName = {
    "org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration",
    "org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration"
}, beforeName = AccountHandoffNames.SERVLET_BROKER)
@ConditionalOnClass({
    JdbcClient.class, JdbcAccountDirectory.class
})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = AccountProperties.PREFIX, name = "enabled", matchIfMissing = true)
public class AccountBlockingStoresAutoConfig {

    /** Names the client the stores need. */
    private static final String CLIENT = "JdbcClient for the account tables";

    /** The remedy for a missing client. */
    private static final String REMEDY
        = "add a JDBC driver and set spring.datasource.url, or declare the account store beans yourself";

    /**
     * The accounts.
     *
     * @param  client       runs the statements.
     * @param  transactions makes a multi-statement write atomic.
     * @param  clock        the clock.
     * @return              the directory.
     */
    @Bean
    @ConditionalOnMissingBean(AccountDirectory.class)
    public JdbcAccountDirectory ultimaNexusAccountDirectory(
        final ObjectProvider<JdbcClient> client, final ObjectProvider<TransactionOperations> transactions,
        final ObjectProvider<Clock> clock) {

        return new JdbcAccountDirectory(AccountRequirements.require(client, CLIENT, REMEDY),
            AccountRequirements.require(transactions, "TransactionOperations for the account tables", REMEDY),
            clock.getIfAvailable(Clock::systemUTC));
    }

    /**
     * The failure counters, locks and session generations.
     *
     * @param  client runs the statements.
     * @return        the store.
     */
    @Bean
    @ConditionalOnMissingBean(SignInStates.class)
    public JdbcSignInStates ultimaNexusSignInStates(final ObjectProvider<JdbcClient> client) {

        return new JdbcSignInStates(AccountRequirements.require(client, CLIENT, REMEDY));
    }

    /**
     * The sign-ins.
     *
     * @param  client runs the statements.
     * @return        the store.
     */
    @Bean
    @ConditionalOnMissingBean(SignInSessions.class)
    public JdbcSignInSessions ultimaNexusSignInSessions(final ObjectProvider<JdbcClient> client) {

        return new JdbcSignInSessions(AccountRequirements.require(client, CLIENT, REMEDY));
    }

    /**
     * The refresh tokens.
     *
     * @param  client runs the statements.
     * @return        the store.
     */
    @Bean
    @ConditionalOnMissingBean(RefreshTokens.class)
    public JdbcRefreshTokens ultimaNexusRefreshTokens(final ObjectProvider<JdbcClient> client) {

        return new JdbcRefreshTokens(AccountRequirements.require(client, CLIENT, REMEDY));
    }

    /**
     * The one-time codes.
     *
     * @param  client runs the statements.
     * @return        the store.
     */
    @Bean
    @ConditionalOnMissingBean(OneTimeTokens.class)
    public JdbcOneTimeTokens ultimaNexusOneTimeTokens(final ObjectProvider<JdbcClient> client) {

        return new JdbcOneTimeTokens(AccountRequirements.require(client, CLIENT, REMEDY));
    }

    /**
     * The links to federated identities.
     *
     * @param  client runs the statements.
     * @param  clock  the clock.
     * @return        the store.
     */
    @Bean
    @ConditionalOnMissingBean(FederatedLinks.class)
    public JdbcFederatedLinks ultimaNexusFederatedLinks(
        final ObjectProvider<JdbcClient> client, final ObjectProvider<Clock> clock) {

        return new JdbcFederatedLinks(AccountRequirements.require(client, CLIENT, REMEDY),
            clock.getIfAvailable(Clock::systemUTC));
    }

    /**
     * The federated hand-off codes in the database, so a cluster's instances redeem each other's codes. Declared only
     * when {@code ultima-nexus.account.federated.handoff-store} is {@code database}: the broker's own store keeps
     * them in memory otherwise.
     *
     * @param  client runs the statements.
     * @param  clock  the clock expiry is measured against.
     * @return        the store.
     */
    @Bean
    @ConditionalOnMissingBean(FederatedHandoffStore.class)
    @ConditionalOnProperty(
        prefix = AccountHandoffNames.PREFIX,
        name = AccountHandoffNames.PROPERTY,
        havingValue = AccountHandoffNames.DATABASE)
    public JdbcFederatedHandoffStore ultimaNexusDurableFederatedHandoffStore(
        final ObjectProvider<JdbcClient> client, final ObjectProvider<Clock> clock) {

        return new JdbcFederatedHandoffStore(AccountRequirements.require(client, CLIENT, REMEDY),
            clock.getIfAvailable(Clock::systemUTC));
    }
}
