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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletion;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletionParticipation;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountProfiles;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountTransaction;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FlowSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.account.KeepOneWithRole;
import dev.daymor.ultimanexus.jvm.infrastructure.account.LinkedProviders;
import dev.daymor.ultimanexus.jvm.infrastructure.account.OneTimeTokenService;
import dev.daymor.ultimanexus.jvm.infrastructure.account.Proof;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SessionGenerationCheck;

/**
 * Deletion of an account and the profile.
 *
 * <p>
 * The erasures it runs are assembled by {@link AccountErasureConfig}, the transaction it runs in by
 * {@link AccountTransactionConfig}, and the application's {@code AccountDeletionListener} beans are its guards and
 * after hooks. With {@code ultima-nexus.account.policy.keep-one-with-role} set, the module adds its own guard that
 * keeps
 * one active holder of that role.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountDeletionConfig {

    /**
     * The stores of what hangs off an account besides its sessions.
     *
     * @param  tokens   the refresh tokens.
     * @param  sessions the sign-ins.
     * @param  states   the failure counters and generations.
     * @param  codes    the one-time codes.
     * @param  links    the federated links.
     * @return          the leftovers.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountDeletion.Leftovers ultimaNexusAccountLeftovers(
        final RefreshTokens tokens, final SignInSessions sessions, final SignInStates states, final OneTimeTokens codes,
        final FederatedLinks links) {

        return new AccountDeletion.Leftovers(tokens, sessions, states, codes, links);
    }

    /**
     * What the application contributes to a deletion.
     *
     * @param  chain       the erasures.
     * @param  listeners   the application's guards and after hooks.
     * @param  transaction the transaction around the deletion.
     * @return             the participation.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountDeletionParticipation ultimaNexusAccountDeletionParticipation(
        final AccountErasureChain chain, final ObjectProvider<AccountDeletionListener> listeners,
        final AccountTransaction transaction) {

        return new AccountDeletionParticipation(chain.erasures(), listeners.orderedStream().toList(), transaction);
    }

    /**
     * The rule that keeps one active holder of the role the operator names; a blank role fails start-up.
     *
     * @param  directory  the accounts.
     * @param  properties the module's properties.
     * @return            the guard.
     */
    @Bean
    @ConditionalOnProperty(prefix = AccountProperties.PREFIX + ".policy", name = "keep-one-with-role")
    KeepOneWithRole ultimaNexusKeepOneWithRole(final AccountDirectory directory, final AccountProperties properties) {

        try {

            return new KeepOneWithRole(directory, properties.policy().keepOneWithRole());
        } catch (final IllegalArgumentException blank) {

            throw AccountRequirements.invalid(AccountProperties.PREFIX + ".policy.keep-one-with-role",
                blank.getMessage(), blank);
        }
    }

    /**
     * Deletion of an account and everything held about it.
     *
     * @param  directory     the accounts.
     * @param  leftovers     the stores of what hangs off an account.
     * @param  proof         proves the owner is present.
     * @param  participation what the application contributes.
     * @param  generations   forgets the cached generation.
     * @param  support       the shared services.
     * @return               the service.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountDeletion ultimaNexusAccountDeletion(
        final AccountDirectory directory, final AccountDeletion.Leftovers leftovers, final Proof proof,
        final AccountDeletionParticipation participation, final SessionGenerationCheck generations,
        final FlowSupport support) {

        return new AccountDeletion(directory, leftovers, proof, participation, generations, support);
    }

    /**
     * The providers an account signs in with, and the removal of one.
     *
     * @param  directory the accounts.
     * @param  links     the federated links.
     * @param  proof     proves the owner is present.
     * @param  support   the shared services.
     * @return           the service.
     */
    @Bean
    @ConditionalOnMissingBean
    LinkedProviders ultimaNexusLinkedProviders(
        final AccountDirectory directory, final FederatedLinks links, final Proof proof, final FlowSupport support) {

        return new LinkedProviders(directory, links, proof, support);
    }

    /**
     * The profile of an account.
     *
     * @param  directory the accounts.
     * @param  codes     the one-time codes.
     * @return           the service.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountProfiles ultimaNexusAccountProfiles(final AccountDirectory directory, final OneTimeTokenService codes) {

        return new AccountProfiles(directory, codes);
    }
}
