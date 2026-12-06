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
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcAccountRetention;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.R2dbcAccountRetention;

/**
 * Registers the purge of the tables that would otherwise grow without bound: refresh tokens, one-time codes and the
 * durable hand-off codes.
 *
 * <p>
 * Each purge is a scheduled, bounded, keyed batch delete claimed by one instance of a cluster, tuned like every
 * other schedule under {@code ultima-nexus.schedule.tasks.<name>.*}. The scheduling port is created only once the
 * database is initialized, and the registration waits for it, so no purge can run before the tables exist. An
 * application with no scheduling port does not start: unbounded token tables are a slow failure nobody would
 * notice.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(after = {
    AccountReactiveStoresAutoConfig.class, AccountBlockingStoresAutoConfig.class
}, afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleAutoConfig")
@ConditionalOnProperty(prefix = AccountProperties.PREFIX, name = "enabled", matchIfMissing = true)
public class AccountRetentionAutoConfig {

    /** Names the scheduling port. */
    private static final String PORT = "ScheduledTaskPort to purge expired tokens";

    /** Names the tuning of the purges. */
    private static final String POLICIES = "ExpiryPolicies to tune the purges";

    /** The remedy for a missing scheduling port. */
    private static final String REMEDY
        = "add the schedule configuration (configuration-spring-schedule), which the account starter brings";

    /** The purges of a reactive application. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnClass({
        DatabaseClient.class, R2dbcAccountRetention.class
    })
    static class ReactiveRetentionConfig {

        /**
         * Registers the purges over the application's {@code DatabaseClient}.
         *
         * @param  port     the scheduling port.
         * @param  client   runs the deletes.
         * @param  clock    the clock.
         * @param  policies resolves the tuning of each purge.
         * @param  settings the account settings, whose refresh-family lifetime the sign-in purge keeps rows for.
         * @return          the marker.
         */
        @Bean
        @DependsOnDatabaseInitialization
        AccountRetentionRegistered ultimaNexusAccountRetention(
            final ObjectProvider<ScheduledTaskPort> port, final ObjectProvider<DatabaseClient> client,
            final ObjectProvider<Clock> clock, final ObjectProvider<ExpiryPolicies> policies,
            final ObjectProvider<AccountSettings> settings) {

            R2dbcAccountRetention.register(AccountRequirements.require(port, PORT, REMEDY),
                AccountRequirements.require(client, "DatabaseClient to purge expired tokens", REMEDY),
                clock.getIfAvailable(Clock::systemUTC), AccountRequirements.require(policies, POLICIES, REMEDY),
                settings.getIfAvailable(AccountSettings::defaults).refreshFamilyLifetime());
            return new AccountRetentionRegistered();
        }
    }

    /** The purges of a servlet application. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass({
        JdbcClient.class, JdbcAccountRetention.class
    })
    static class BlockingRetentionConfig {

        /**
         * Registers the purges over the application's {@code JdbcClient}.
         *
         * @param  port     the scheduling port.
         * @param  client   runs the deletes.
         * @param  clock    the clock.
         * @param  policies resolves the tuning of each purge.
         * @param  settings the account settings, whose refresh-family lifetime the sign-in purge keeps rows for.
         * @return          the marker.
         */
        @Bean
        @DependsOnDatabaseInitialization
        AccountRetentionRegistered ultimaNexusAccountRetention(
            final ObjectProvider<ScheduledTaskPort> port, final ObjectProvider<JdbcClient> client,
            final ObjectProvider<Clock> clock, final ObjectProvider<ExpiryPolicies> policies,
            final ObjectProvider<AccountSettings> settings) {

            JdbcAccountRetention.register(AccountRequirements.require(port, PORT, REMEDY),
                AccountRequirements.require(client, "JdbcClient to purge expired tokens", REMEDY),
                clock.getIfAvailable(Clock::systemUTC), AccountRequirements.require(policies, POLICIES, REMEDY),
                settings.getIfAvailable(AccountSettings::defaults).refreshFamilyLifetime());
            return new AccountRetentionRegistered();
        }
    }
}
