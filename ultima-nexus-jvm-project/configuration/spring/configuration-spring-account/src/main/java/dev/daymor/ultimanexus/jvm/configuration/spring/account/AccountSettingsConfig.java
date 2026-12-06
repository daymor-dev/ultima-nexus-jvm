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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailComposer;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.PasswordBlocklist;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.Backoff;
import dev.daymor.ultimanexus.jvm.infrastructure.account.BundledPasswordBlocklist;
import dev.daymor.ultimanexus.jvm.infrastructure.account.EnglishAccountMailComposer;
import dev.daymor.ultimanexus.jvm.infrastructure.account.OneTimeSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordHashing;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordPolicy;

/**
 * The settings and hooks of the module: lifetimes, the password rules and hash cost, and the application's decisions
 * with the module's defaults beneath them.
 *
 * <p>
 * Each is declared only when the application declares none, so an {@code AccountPolicy}, an
 * {@code AccountMailComposer}, a {@code PasswordBlocklist} or an {@code AccountEvents} bean of the application
 * replaces the default. An application blocklist is added to the bundled list, never put in its place.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountSettingsConfig {

    /**
     * The lifetimes and the lock.
     *
     * @param  properties the module's properties.
     * @return            the settings.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountSettings ultimaNexusAccountSettings(final AccountProperties properties) {

        final AccountProperties.Tokens tokens = properties.tokens();
        final AccountProperties.Backoff backoff = properties.backoff();

        return new AccountSettings(tokens.accessLifetime(), tokens.refreshIdleLifetime(),
            tokens.refreshFamilyLifetime(), tokens.stepUpMaxAge(), tokens.claimCacheTtl(),
            new Backoff(backoff.freeAttempts(), backoff.base(), backoff.cap()));
    }

    /**
     * The lifetimes of the mailed codes.
     *
     * @param  properties the module's properties.
     * @return            the settings.
     */
    @Bean
    @ConditionalOnMissingBean
    OneTimeSettings ultimaNexusOneTimeSettings(final AccountProperties properties) {

        final AccountProperties.Codes codes = properties.codes();

        try {

            return new OneTimeSettings(codes.verification(), codes.passwordReset(), codes.passwordChange(),
                codes.emailChange(), codes.emailChangeReport(), codes.resendInterval(), codes.applicationMaximum());
        } catch (final IllegalArgumentException unusable) {

            throw AccountRequirements.invalid(AccountProperties.PREFIX + ".codes", unusable.getMessage(), unusable);
        }
    }

    /**
     * The password hash at the configured cost; a cost below the OWASP minimum fails start-up.
     *
     * @param  properties the module's properties.
     * @return            the hashing.
     */
    @Bean
    @ConditionalOnMissingBean
    PasswordHashing ultimaNexusPasswordHashing(final AccountProperties properties) {

        final AccountProperties.Hashing hashing = properties.hashing();

        try {

            return new PasswordHashing(hashing.memoryKib(), hashing.iterations(), hashing.parallelism());
        } catch (final IllegalArgumentException weak) {

            throw AccountRequirements.invalid(AccountProperties.PREFIX + ".hashing", weak.getMessage(), weak);
        }
    }

    /**
     * The password rules over the bundled blocklist and the application's, when it declares one.
     *
     * @param  blocklist  the application's blocklist, if any.
     * @param  properties the module's properties.
     * @return            the policy.
     */
    @Bean
    @ConditionalOnMissingBean
    PasswordPolicy ultimaNexusPasswordPolicy(
        final ObjectProvider<PasswordBlocklist> blocklist, final AccountProperties properties) {

        final PasswordBlocklist bundled = new BundledPasswordBlocklist();
        final PasswordBlocklist application = blocklist.getIfAvailable();

        final PasswordBlocklist combined;

        if (application == null) {

            combined = bundled;
        } else {

            combined = candidate -> bundled.blocks(candidate) || application.blocks(candidate);
        }

        try {

            return new PasswordPolicy(combined, properties.policy().passwordMinScore());
        } catch (final IllegalArgumentException outOfRange) {

            throw AccountRequirements.invalid(AccountProperties.PREFIX + ".policy.password-min-score",
                outOfRange.getMessage(), outOfRange);
        }
    }

    /**
     * The account policy of the properties.
     *
     * @param  properties the module's properties.
     * @return            the policy.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountPolicy ultimaNexusAccountPolicy(final AccountProperties properties) {

        return new PropertiesAccountPolicy(properties);
    }

    /**
     * The English wording of the mails.
     *
     * @return the composer.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountMailComposer ultimaNexusAccountMailComposer() {

        return new EnglishAccountMailComposer();
    }

    /**
     * The listener that ignores every event.
     *
     * @return the listener.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountEvents ultimaNexusAccountEvents() {

        return AccountEvents.NONE;
    }
}
