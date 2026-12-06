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
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedConnector;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountFederatedConnector;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FederatedLinkPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FlowSupport;

/**
 * Tells the federated broker which account a provider identity opens: the module's {@link FederatedLinkPolicy}.
 *
 * <p>
 * Declared only when the application declares no linker of its own, so an application whose rules differ replaces
 * the policy by declaring a {@code FederatedAccountLinker} (or, on WebFlux, a {@code ReactiveFederatedAccountLinker})
 * bean. The policy links by a provider-verified address only and never by an unverified or missing one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(ReactiveFederatedAccountLinker.class)
class AccountFederatedConfig {

    /** The linker of a reactive application, which is the policy itself. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    static class ReactiveLinkerConfig {

        /**
         * The policy, which is the reactive linker.
         *
         * @param  directory the accounts.
         * @param  links     the links.
         * @param  policy    what the application decides about accounts.
         * @param  support   the mails, the background runner, the clock and the audit hook.
         * @return           the policy.
         */
        @Bean
        @ConditionalOnMissingBean(ReactiveFederatedAccountLinker.class)
        FederatedLinkPolicy ultimaNexusFederatedLinkPolicy(
            final AccountDirectory directory, final FederatedLinks links, final AccountPolicy policy,
            final FlowSupport support) {

            return new FederatedLinkPolicy(directory, links, policy, support);
        }

        /**
         * The connected-identity routes of the broker over the module's links.
         *
         * @param  directory the accounts.
         * @param  links     the links.
         * @param  clock     the clock.
         * @param  events    the application's listener.
         * @return           the connector.
         */
        @Bean
        @ConditionalOnMissingBean(ReactiveFederatedConnector.class)
        AccountFederatedConnector ultimaNexusFederatedConnector(
            final AccountDirectory directory, final FederatedLinks links, final ObjectProvider<Clock> clock,
            final AccountEvents events) {

            return new AccountFederatedConnector(directory, links, clock.getIfAvailable(Clock::systemUTC), events);
        }
    }

    /** The linker of a servlet application, which waits for the policy's decision. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class BlockingLinkerConfig {

        /**
         * The blocking linker.
         *
         * @param  directory the accounts.
         * @param  links     the links.
         * @param  policy    what the application decides about accounts.
         * @param  support   the mails, the background runner, the clock and the audit hook.
         * @return           the blocking linker.
         */
        @Bean
        @ConditionalOnMissingBean(FederatedAccountLinker.class)
        FederatedAccountLinker ultimaNexusBlockingFederatedAccountLinker(
            final AccountDirectory directory, final FederatedLinks links, final AccountPolicy policy,
            final FlowSupport support) {

            return new FederatedLinkPolicy(directory, links, policy, support).blocking();
        }

        /**
         * The blocking connected-identity routes of the broker over the module's links.
         *
         * @param  directory the accounts.
         * @param  links     the links.
         * @param  clock     the clock.
         * @param  events    the application's listener.
         * @return           the blocking connector.
         */
        @Bean
        @ConditionalOnMissingBean(FederatedConnector.class)
        FederatedConnector ultimaNexusBlockingFederatedConnector(
            final AccountDirectory directory, final FederatedLinks links, final ObjectProvider<Clock> clock,
            final AccountEvents events) {

            return new AccountFederatedConnector(directory, links, clock.getIfAvailable(Clock::systemUTC), events)
                .blocking();
        }
    }
}
