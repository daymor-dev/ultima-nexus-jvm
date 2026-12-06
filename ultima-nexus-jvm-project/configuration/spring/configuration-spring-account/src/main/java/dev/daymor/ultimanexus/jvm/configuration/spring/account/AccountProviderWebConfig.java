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

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveProviderController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc.MvcProviderController;
import dev.daymor.ultimanexus.jvm.infrastructure.account.LinkedProviders;

/**
 * The routes of the providers a signed-in person signs in with, for a servlet and for a reactive application.
 *
 * <p>
 * Each controller is declared only when the application declares none of its type.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountProviderWebConfig {

    /** The controller of a servlet application. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(MvcProviderController.class)
    static class Servlet {

        /**
         * The routes of the providers a signed-in person signs in with.
         *
         * @param  providers  lists and removes the providers.
         * @param  properties the module's properties, for the bound of a wait.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        MvcProviderController
            ultimaNexusMvcProviderController(final LinkedProviders providers, final AccountProperties properties) {

            return new MvcProviderController(providers, AccountMvcWebConfig.callTimeout(properties));
        }
    }

    /** The controller of a reactive application. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnClass(ReactiveProviderController.class)
    static class Reactive {

        /**
         * The routes of the providers a signed-in person signs in with.
         *
         * @param  providers lists and removes the providers.
         * @return           the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        ReactiveProviderController ultimaNexusReactiveProviderController(final LinkedProviders providers) {

            return new ReactiveProviderController(providers);
        }
    }
}
