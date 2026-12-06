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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagStore;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;

/**
 * Wires the opt-in admin endpoint over the flag-override store.
 *
 * <p>
 * A separate auto-configuration ordered after {@link FeatureFlagStoreAutoConfig}
 * on purpose: the controllers are conditional on the store bean, and a
 * {@code @ConditionalOnBean} is only reliable once every configuration that
 * defines that bean has been processed. Declared as a sibling of the store
 * definitions it was evaluated too early, and the reactive routes were never
 * mounted.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagProperties.AdminProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = FeatureFlagStoreAutoConfig.class)
@ConditionalOnClass(FlagOverrides.class)
@ConditionalOnProperty(prefix = "ultima-nexus.feature-flags", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(FeatureFlagProperties.class)
public class FeatureFlagAdminAutoConfig {

    /**
     * The blocking admin endpoint.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.security.core.Authentication")
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnProperty(prefix = "ultima-nexus.feature-flags.admin", name = "enabled", havingValue = "true")
    public static class ServletAdminConfiguration {

        /**
         * Registers the admin routes.
         *
         * @param  store      the blocking store.
         * @param  overrides  the in-memory overrides.
         * @param  properties the configured rules and admin role.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnBean(FlagStore.class)
        @ConditionalOnMissingBean(FlagAdminController.class)
        public FlagAdminController flagAdminController(
            final FlagStore store, final FlagOverrides overrides, final FeatureFlagProperties properties) {

            return new FlagAdminController(store, overrides, properties);
        }
    }

    /**
     * The reactive admin endpoint.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.security.core.Authentication")
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnProperty(prefix = "ultima-nexus.feature-flags.admin", name = "enabled", havingValue = "true")
    public static class ReactiveAdminConfiguration {

        /**
         * Registers the admin routes.
         *
         * @param  store      the reactive store.
         * @param  overrides  the in-memory overrides.
         * @param  properties the configured rules and admin role.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnBean(ReactiveFlagStore.class)
        @ConditionalOnMissingBean(ReactiveFlagAdminController.class)
        public ReactiveFlagAdminController reactiveFlagAdminController(
            final ReactiveFlagStore store, final FlagOverrides overrides, final FeatureFlagProperties properties) {

            return new ReactiveFlagAdminController(store, overrides, properties);
        }
    }
}
