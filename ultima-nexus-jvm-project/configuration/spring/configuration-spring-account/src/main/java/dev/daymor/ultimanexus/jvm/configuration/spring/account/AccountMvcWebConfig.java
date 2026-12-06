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

import java.time.Duration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountWebSettings;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AuthCookies;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc.MvcAccountAdvice;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc.MvcAccountController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc.MvcRegistrationController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc.MvcSessionController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc.MvcStepUpController;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletion;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountProfiles;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountRegistration;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FirstPassword;
import dev.daymor.ultimanexus.jvm.infrastructure.account.IdentifierChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordRecovery;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SignInService;
import dev.daymor.ultimanexus.jvm.infrastructure.account.StepUp;

/**
 * The account controllers of a servlet application.
 *
 * <p>
 * Each is declared only when the application declares none of its type, and a scoped advice answers their refusals
 * without touching the application's own error handling. Every controller waits for the services on the request's
 * thread for at most {@code ultima-nexus.account.web.call-timeout}, which must be positive: a value that is not
 * stops the start naming the setting.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(MvcSessionController.class)
class AccountMvcWebConfig {

    /** The setting that bounds a wait. */
    private static final String CALL_TIMEOUT = AccountProperties.PREFIX + ".web.call-timeout";

    /**
     * The routes that open, renew and end one session.
     *
     * @param  signIn     signs in.
     * @param  families   renews and ends sessions.
     * @param  cookies    builds a browser's cookies.
     * @param  settings   names the refresh cookie.
     * @param  properties the module's properties, for the bound of a wait.
     * @return            the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    MvcSessionController ultimaNexusMvcSessionController(
        final SignInService signIn, final RefreshFamilies families, final AuthCookies cookies,
        final AccountWebSettings settings, final AccountProperties properties) {

        return new MvcSessionController(signIn, families, cookies, settings, callTimeout(properties));
    }

    /**
     * The routes that end every session and prove the password again.
     *
     * @param  families   renews and ends sessions.
     * @param  stepUp     gives a fresh authentication.
     * @param  cookies    builds a browser's cookies.
     * @param  lifetimes  gives the access token's lifetime.
     * @param  properties the module's properties, for the bound of a wait.
     * @return            the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    MvcStepUpController ultimaNexusMvcStepUpController(
        final RefreshFamilies families, final StepUp stepUp, final AuthCookies cookies, final AccountSettings lifetimes,
        final AccountProperties properties) {

        return new MvcStepUpController(families, stepUp, cookies, lifetimes, callTimeout(properties));
    }

    /**
     * The public routes of registration and recovery.
     *
     * @param  registration registers and confirms addresses.
     * @param  recovery     recovers passwords.
     * @param  identifiers  reverts a reported change of address.
     * @param  properties   the module's properties, for the bound of a wait.
     * @return              the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    MvcRegistrationController ultimaNexusMvcRegistrationController(
        final AccountRegistration registration, final PasswordRecovery recovery, final IdentifierChanges identifiers,
        final AccountProperties properties) {

        return new MvcRegistrationController(registration, recovery, identifiers, callTimeout(properties));
    }

    /**
     * The routes of a signed-in person's own account.
     *
     * @param  profiles        reads the profile.
     * @param  deletion        deletes the account.
     * @param  passwordChanges changes the password.
     * @param  firstPassword   sets the first password.
     * @param  identifiers     changes the username and the address.
     * @param  cookies         builds a browser's cookies.
     * @param  properties      the module's properties, for the bound of a wait.
     * @return                 the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    MvcAccountController ultimaNexusMvcAccountController(
        final AccountProfiles profiles, final AccountDeletion deletion, final PasswordChanges passwordChanges,
        final FirstPassword firstPassword, final IdentifierChanges identifiers, final AuthCookies cookies,
        final AccountProperties properties) {

        return new MvcAccountController(profiles, deletion, passwordChanges, firstPassword, identifiers, cookies,
            callTimeout(properties));
    }

    /**
     * Answers the refusals of the account controllers.
     *
     * @return the advice.
     */
    @Bean
    @ConditionalOnMissingBean
    MvcAccountAdvice ultimaNexusMvcAccountAdvice() {

        return new MvcAccountAdvice();
    }

    static Duration callTimeout(final AccountProperties properties) {

        final Duration timeout = properties.web().callTimeout();

        if (timeout.isZero() || timeout.isNegative()) {

            throw AccountRequirements.invalid(CALL_TIMEOUT, "'" + timeout + "' must be longer than zero", null);
        }
        return timeout;
    }
}
