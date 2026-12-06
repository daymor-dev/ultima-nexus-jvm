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

package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagStore;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrideReloader;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store.JdbcFlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store.R2dbcFlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;

/**
 * Wires the optional writable flag-override store; {@link FeatureFlagAdminAutoConfig} adds the admin endpoint over it.
 *
 * <p>
 * Nothing here is active by default: the flags stay read-only, as configured,
 * until {@code ultima-nexus.feature-flags.store.type} names {@code jdbc} or
 * {@code r2dbc}. The store's overrides are held in a {@link FlagOverrides}
 * snapshot that {@link FeatureFlagAutoConfig} merges over the configured
 * rules, reloaded on the configured interval so every instance converges.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagProperties.StoreProperties
 * @since  0.9.0
 */
@AutoConfiguration(before = FeatureFlagAutoConfig.class)
@ConditionalOnClass(FlagOverrides.class)
@ConditionalOnProperty(prefix = "ultima-nexus.feature-flags", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(FeatureFlagProperties.class)
public class FeatureFlagStoreAutoConfig {

    /** The property prefix of the store settings. */
    static final String STORE_PREFIX = "ultima-nexus.feature-flags.store";

    /** The property naming the store type. */
    static final String TYPE = "type";

    /** The longest one reactive reload waits for the database. */
    private static final Duration RELOAD_TIMEOUT = Duration.ofSeconds(30);

    /**
     * Registers the in-memory overrides evaluation reads.
     *
     * @return the overrides, empty until the first reload.
     */
    @Bean
    @ConditionalOnMissingBean(FlagOverrides.class)
    @ConditionalOnProperty(prefix = STORE_PREFIX, name = TYPE, havingValue = "jdbc")
    public FlagOverrides jdbcFlagOverrides() {

        return new FlagOverrides();
    }

    /**
     * Registers the in-memory overrides evaluation reads.
     *
     * @return the overrides, empty until the first reload.
     */
    @Bean
    @ConditionalOnMissingBean(FlagOverrides.class)
    @ConditionalOnProperty(prefix = STORE_PREFIX, name = TYPE, havingValue = "r2dbc")
    public FlagOverrides r2dbcFlagOverrides() {

        return new FlagOverrides();
    }

    /**
     * The blocking store.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @AutoConfiguration
    @ConditionalOnClass({
        JdbcFlagStore.class, JdbcClient.class
    })
    @ConditionalOnProperty(prefix = STORE_PREFIX, name = TYPE, havingValue = "jdbc")
    public static class JdbcStoreConfiguration {

        /**
         * Registers the JDBC store, creating its table when asked to, once the database is initialized.
         *
         * @param  client     runs the statements.
         * @param  properties the configured store.
         * @return            the store.
         */
        @Bean
        @DependsOnDatabaseInitialization
        @ConditionalOnMissingBean(FlagStore.class)
        public JdbcFlagStore jdbcFlagStore(final JdbcClient client, final FeatureFlagProperties properties) {

            final JdbcFlagStore store = new JdbcFlagStore(client);

            if (properties.store().initializeSchema()) {

                store.createTable();
            }
            return store;
        }

        /**
         * Reloads the overrides on the configured interval, starting once the database is initialized so the first
         * reload meets the migrated table.
         *
         * @param  store      the blocking store.
         * @param  overrides  the in-memory overrides.
         * @param  properties the configured store.
         * @return            the started reloader, closed with the context.
         */
        @Bean(destroyMethod = "close")
        @DependsOnDatabaseInitialization
        public FlagOverrideReloader jdbcFlagOverrideReloader(
            final FlagStore store, final FlagOverrides overrides, final FeatureFlagProperties properties) {

            final FlagOverrideReloader reloader
                = new FlagOverrideReloader(() -> overrides.replace(store.overrides()), properties.store().refresh());
            reloader.start();
            return reloader;
        }
    }

    /**
     * The reactive store.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @AutoConfiguration
    @ConditionalOnClass({
        R2dbcFlagStore.class, DatabaseClient.class
    })
    @ConditionalOnProperty(prefix = STORE_PREFIX, name = TYPE, havingValue = "r2dbc")
    public static class R2dbcStoreConfiguration {

        /**
         * Registers the R2DBC store, creating its table when asked to, once the database is initialized.
         *
         * @param  client      runs the statements.
         * @param  properties  the configured store.
         * @param  environment the application's environment, read for the startup timeout.
         * @return             the store.
         */
        @Bean
        @DependsOnDatabaseInitialization
        @ConditionalOnMissingBean(ReactiveFlagStore.class)
        public R2dbcFlagStore r2dbcFlagStore(
            final DatabaseClient client, final FeatureFlagProperties properties, final Environment environment) {

            final R2dbcFlagStore store = new R2dbcFlagStore(client);

            if (properties.store().initializeSchema()) {

                StartupBlocking.from(environment)
                    .await("the feature-flag table",
                        Mono.from(JdkFlowAdapter.flowPublisherToFlux(store.createTable())));
            }
            return store;
        }

        /**
         * Reloads the overrides on the configured interval, starting once the database is initialized so the first
         * reload meets the migrated table.
         *
         * @param  store      the reactive store.
         * @param  overrides  the in-memory overrides.
         * @param  properties the configured store.
         * @return            the started reloader, closed with the context.
         */
        @Bean(destroyMethod = "close")
        @DependsOnDatabaseInitialization
        public FlagOverrideReloader r2dbcFlagOverrideReloader(
            final ReactiveFlagStore store, final FlagOverrides overrides, final FeatureFlagProperties properties) {

            final FlagOverrideReloader reloader = new FlagOverrideReloader(() -> {

                final Map<String, Boolean> loaded
                    = Mono.from(JdkFlowAdapter.flowPublisherToFlux(store.overrides())).block(RELOAD_TIMEOUT);

                if (loaded != null) {

                    overrides.replace(loaded);
                }
            }, properties.store().refresh());
            reloader.start();
            return reloader;
        }
    }
}
