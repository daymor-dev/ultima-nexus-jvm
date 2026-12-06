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

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountRegistration;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FirstPassword;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FlowSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.account.IdentifierChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordRecovery;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordSecurity;
import dev.daymor.ultimanexus.jvm.infrastructure.account.Proof;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;

/**
 * The credential flows: registration, recovery, and changes of password, username and address.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountFlowConfig {

    /**
     * Registration and address confirmation.
     *
     * @param  directory the accounts.
     * @param  security  the password rules and hash.
     * @param  policy    what the application decides about accounts.
     * @param  support   the shared services.
     * @return           the service.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountRegistration ultimaNexusAccountRegistration(
        final AccountDirectory directory, final PasswordSecurity security, final AccountPolicy policy,
        final FlowSupport support) {

        return new AccountRegistration(directory, security, policy, support);
    }

    /**
     * Forgotten and reset passwords.
     *
     * @param  directory the accounts.
     * @param  security  the password rules and hash.
     * @param  families  ends the sessions.
     * @param  support   the shared services.
     * @return           the service.
     */
    @Bean
    @ConditionalOnMissingBean
    PasswordRecovery ultimaNexusPasswordRecovery(
        final AccountDirectory directory, final PasswordSecurity security, final RefreshFamilies families,
        final FlowSupport support) {

        return new PasswordRecovery(directory, security, families, support);
    }

    /**
     * Changes of password.
     *
     * @param  directory the accounts.
     * @param  proof     proves the owner is present.
     * @param  security  the password rules and hash.
     * @param  support   the shared services.
     * @return           the service.
     */
    @Bean
    @ConditionalOnMissingBean
    PasswordChanges ultimaNexusPasswordChanges(
        final AccountDirectory directory, final Proof proof, final PasswordSecurity security,
        final FlowSupport support) {

        return new PasswordChanges(directory, proof, security, support);
    }

    /**
     * The first password of a federated account.
     *
     * @param  directory the accounts.
     * @param  proof     proves the owner is present.
     * @param  security  the password rules and hash.
     * @param  support   the shared services.
     * @return           the service.
     */
    @Bean
    @ConditionalOnMissingBean
    FirstPassword ultimaNexusFirstPassword(
        final AccountDirectory directory, final Proof proof, final PasswordSecurity security,
        final FlowSupport support) {

        return new FirstPassword(directory, proof, security, support);
    }

    /**
     * Changes of username and address.
     *
     * @param  directory the accounts.
     * @param  proof     proves the owner is present.
     * @param  policy    what the application decides about accounts.
     * @param  support   the shared services.
     * @return           the service.
     */
    @Bean
    @ConditionalOnMissingBean
    IdentifierChanges ultimaNexusIdentifierChanges(
        final AccountDirectory directory, final Proof proof, final AccountPolicy policy, final FlowSupport support) {

        return new IdentifierChanges(directory, proof, policy, support);
    }
}
