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

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountWebSettings;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AuthCookies;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveAccountAdvice;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveAccountController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveRegistrationController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveSessionController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveStepUpController;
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
 * The account controllers of a reactive application.
 *
 * <p>
 * Each is declared only when the application declares none of its type, and a scoped advice answers their refusals
 * as RFC 9457 problems ahead of the application's general error handling.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass(ReactiveSessionController.class)
class AccountReactiveWebConfig {

    /**
     * The routes that open, renew and end one session.
     *
     * @param  signIn   signs in.
     * @param  families renews and ends sessions.
     * @param  cookies  builds a browser's cookies.
     * @param  settings names the refresh cookie.
     * @return          the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    ReactiveSessionController ultimaNexusReactiveSessionController(
        final SignInService signIn, final RefreshFamilies families, final AuthCookies cookies,
        final AccountWebSettings settings) {

        return new ReactiveSessionController(signIn, families, cookies, settings);
    }

    /**
     * The routes that end every session and prove the password again.
     *
     * @param  families  renews and ends sessions.
     * @param  stepUp    gives a fresh authentication.
     * @param  cookies   builds a browser's cookies.
     * @param  lifetimes gives the access token's lifetime.
     * @return           the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    ReactiveStepUpController ultimaNexusReactiveStepUpController(
        final RefreshFamilies families, final StepUp stepUp, final AuthCookies cookies,
        final AccountSettings lifetimes) {

        return new ReactiveStepUpController(families, stepUp, cookies, lifetimes);
    }

    /**
     * The public routes of registration and recovery.
     *
     * @param  registration registers and confirms addresses.
     * @param  recovery     recovers passwords.
     * @param  identifiers  reverts a reported change of address.
     * @return              the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    ReactiveRegistrationController ultimaNexusReactiveRegistrationController(
        final AccountRegistration registration, final PasswordRecovery recovery, final IdentifierChanges identifiers) {

        return new ReactiveRegistrationController(registration, recovery, identifiers);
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
     * @return                 the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    ReactiveAccountController ultimaNexusReactiveAccountController(
        final AccountProfiles profiles, final AccountDeletion deletion, final PasswordChanges passwordChanges,
        final FirstPassword firstPassword, final IdentifierChanges identifiers, final AuthCookies cookies) {

        return new ReactiveAccountController(profiles, deletion, passwordChanges, firstPassword, identifiers, cookies);
    }

    /**
     * Answers the refusals of the account controllers.
     *
     * @return the advice.
     */
    @Bean
    @ConditionalOnMissingBean
    ReactiveAccountAdvice ultimaNexusReactiveAccountAdvice() {

        return new ReactiveAccountAdvice();
    }
}
