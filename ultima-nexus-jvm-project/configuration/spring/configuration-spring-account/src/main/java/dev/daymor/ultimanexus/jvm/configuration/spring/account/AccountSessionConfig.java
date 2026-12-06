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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordHashing;
import dev.daymor.ultimanexus.jvm.infrastructure.account.Proof;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SessionGenerationCheck;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SignInService;
import dev.daymor.ultimanexus.jvm.infrastructure.account.StepUp;
import dev.daymor.ultimanexus.jvm.infrastructure.account.TokenIssuer;

/**
 * The services that open, renew and prove a session.
 *
 * <p>
 * The {@link SessionGenerationCheck} is a {@code TokenClaimCheck}, so the framework's JWT decoder compares the
 * {@code ver} claim of every access token with the account's current generation: a sign-out of every session, a
 * reset or a change of password stops the tokens already issued.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountSessionConfig {

    /**
     * Signs the access tokens with the chain's own key.
     *
     * @param  encoder  the framework's encoder, present when a signing secret is configured.
     * @param  settings the lifetimes.
     * @param  clock    the clock.
     * @param  chain    the chain's properties, naming the claim the roles are read from.
     * @return          the issuer.
     */
    @Bean
    @ConditionalOnMissingBean
    TokenIssuer ultimaNexusTokenIssuer(
        final ObjectProvider<JwtEncoder> encoder, final AccountSettings settings, final ObjectProvider<Clock> clock,
        final SecurityFilterChainProperties chain) {

        if (!TokenIssuer.ROLES_CLAIM.equals(chain.jwt().rolesClaim())) {

            throw AccountRequirements.invalid("ultima-nexus.security.filter-chain.jwt.roles-claim",
                "the account module writes the roles in the '"
                    + TokenIssuer.ROLES_CLAIM
                    + "' claim, but the chain reads '"
                    + chain.jwt().rolesClaim()
                    + "'; remove the setting or set it to '"
                    + TokenIssuer.ROLES_CLAIM
                    + "'",
                null);
        }
        return new TokenIssuer(AccountRequirements.require(encoder, "JwtEncoder to sign access tokens",
            "set ultima-nexus.security.filter-chain.jwt.signing-secret (at least 32 bytes, from the environment)"
                + " or declare a JwtEncoder bean"),
            settings, clock.getIfAvailable(Clock::systemUTC));
    }

    /**
     * Makes a revoked or superseded access token stop working.
     *
     * @param  directory the accounts.
     * @param  states    the session generations.
     * @param  settings  the cache lifetime.
     * @return           the check.
     */
    @Bean
    @ConditionalOnMissingBean
    SessionGenerationCheck ultimaNexusSessionGenerationCheck(
        final AccountDirectory directory, final SignInStates states, final AccountSettings settings) {

        return new SessionGenerationCheck(directory, states, settings);
    }

    /**
     * Opens, rotates and ends families of refresh tokens.
     *
     * @param  tokens      the refresh tokens.
     * @param  sessions    the sign-ins.
     * @param  states      the session generations.
     * @param  directory   the accounts.
     * @param  issuer      signs the access tokens.
     * @param  generations forgets a cached generation.
     * @param  events      the application's listener.
     * @return             the families.
     */
    @Bean
    @ConditionalOnMissingBean
    RefreshFamilies ultimaNexusRefreshFamilies(
        final RefreshTokens tokens, final SignInSessions sessions, final SignInStates states,
        final AccountDirectory directory, final TokenIssuer issuer, final SessionGenerationCheck generations,
        final AccountEvents events) {

        return new RefreshFamilies(tokens, sessions, states, directory, issuer, generations, events);
    }

    /**
     * Decides whether a password signs an account in.
     *
     * @param  directory the accounts.
     * @param  states    the failure counters.
     * @param  hashing   checks the password.
     * @param  families  opens the session.
     * @param  settings  the backoff.
     * @param  clock     the clock.
     * @param  events    the application's listener.
     * @return           the service.
     */
    @Bean
    @ConditionalOnMissingBean
    SignInService ultimaNexusSignInService(
        final AccountDirectory directory, final SignInStates states, final PasswordHashing hashing,
        final RefreshFamilies families, final AccountSettings settings, final ObjectProvider<Clock> clock,
        final AccountEvents events) {

        return new SignInService(directory, states, hashing, families, settings, clock.getIfAvailable(Clock::systemUTC),
            events);
    }

    /**
     * Asks a sensitive action for a recent sign-in.
     *
     * @param  signIn   checks the password.
     * @param  sessions the sign-ins.
     * @param  states   the session generations.
     * @param  issuer   signs the fresh access token.
     * @param  settings the window.
     * @param  clock    the clock.
     * @param  events   the application's listener.
     * @return          the step-up.
     */
    @Bean
    @ConditionalOnMissingBean
    StepUp ultimaNexusStepUp(
        final SignInService signIn, final SignInSessions sessions, final SignInStates states, final TokenIssuer issuer,
        final AccountSettings settings, final ObjectProvider<Clock> clock, final AccountEvents events) {

        return new StepUp(signIn, sessions, states, issuer, settings, clock.getIfAvailable(Clock::systemUTC), events);
    }

    /**
     * Groups the services that prove an owner is present.
     *
     * @param  families ends the sessions.
     * @param  signIn   checks the password.
     * @param  stepUp   checks the age of the sign-in.
     * @return          the proof.
     */
    @Bean
    @ConditionalOnMissingBean
    Proof ultimaNexusProof(final RefreshFamilies families, final SignInService signIn, final StepUp stepUp) {

        return new Proof(families, signIn, stepUp);
    }
}
