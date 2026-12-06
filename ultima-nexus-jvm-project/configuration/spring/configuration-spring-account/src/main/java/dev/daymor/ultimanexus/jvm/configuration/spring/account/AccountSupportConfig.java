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
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailComposer;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountMailer;
import dev.daymor.ultimanexus.jvm.infrastructure.account.BackgroundWork;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FlowSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.account.OneTimeSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.OneTimeTokenService;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordHashing;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordSecurity;

/**
 * What every credential flow shares: the one-time codes, the mailer over the framework's notification port, the
 * runner of the work that follows an answer, and the password rules.
 *
 * <p>
 * The mailer follows the web stack: a reactive application sends through the {@code ReactiveNotificationPort}, a
 * servlet one through the blocking {@code NotificationPort}. Without the port the application does not start,
 * naming it, since a module that cannot mail a code cannot confirm an address or reset a password.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountSupportConfig {

    /** The remedy for a missing notification port. */
    private static final String PORT_REMEDY
        = "add the notification starter (a mail sender with ultima-nexus.notification.mail.from, or a port of your"
            + " own)";

    /**
     * The one-time codes.
     *
     * @param  codes    the code store.
     * @param  settings the lifetimes.
     * @param  clock    the clock.
     * @return          the service.
     */
    @Bean
    @ConditionalOnMissingBean
    OneTimeTokenService ultimaNexusOneTimeTokenService(
        final OneTimeTokens codes, final OneTimeSettings settings, final ObjectProvider<Clock> clock) {

        return new OneTimeTokenService(codes, settings, clock.getIfAvailable(Clock::systemUTC));
    }

    /**
     * Groups the services every flow shares.
     *
     * @param  codes  the one-time codes.
     * @param  mailer sends the mails.
     * @param  clock  the clock.
     * @param  events the application's listener.
     * @return        the support.
     */
    @Bean
    @ConditionalOnMissingBean
    FlowSupport ultimaNexusFlowSupport(
        final OneTimeTokenService codes, final AccountMailer mailer, final ObjectProvider<Clock> clock,
        final AccountEvents events) {

        return new FlowSupport(codes, mailer, BackgroundWork.detached(), clock.getIfAvailable(Clock::systemUTC),
            events);
    }

    /**
     * The password rules and the hash.
     *
     * @param  policy  what a password must satisfy.
     * @param  hashing how it is hashed.
     * @return         the pair.
     */
    @Bean
    @ConditionalOnMissingBean
    PasswordSecurity ultimaNexusPasswordSecurity(final PasswordPolicy policy, final PasswordHashing hashing) {

        return new PasswordSecurity(policy, hashing);
    }

    /** The mailer of a reactive application. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    static class ReactiveMailerConfig {

        /**
         * Sends through the reactive notification port.
         *
         * @param  composer words the mails.
         * @param  port     the transport.
         * @return          the mailer.
         */
        @Bean
        @ConditionalOnMissingBean
        AccountMailer ultimaNexusAccountMailer(
            final AccountMailComposer composer, final ObjectProvider<ReactiveNotificationPort> port) {

            return new AccountMailer(composer,
                AccountRequirements.require(port, "ReactiveNotificationPort to mail the codes", PORT_REMEDY));
        }
    }

    /** The mailer of a servlet application. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class BlockingMailerConfig {

        /**
         * Sends through the blocking notification port.
         *
         * @param  composer words the mails.
         * @param  port     the transport.
         * @return          the mailer.
         */
        @Bean
        @ConditionalOnMissingBean
        AccountMailer
            ultimaNexusAccountMailer(final AccountMailComposer composer, final ObjectProvider<NotificationPort> port) {

            return AccountMailer.blocking(composer,
                AccountRequirements.require(port, "NotificationPort to mail the codes", PORT_REMEDY));
        }
    }
}
