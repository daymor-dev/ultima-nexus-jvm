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
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The operator's settings of the local account module.
 *
 * <p>
 * {@code ultima-nexus.account.enabled=false} switches the whole module off. Every value has the module's recommended
 * default, so an application sets only what differs. The signing secret of
 * the access tokens is not here: it is the framework's own
 * {@code ultima-nexus.security.filter-chain.jwt.signing-secret}.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.account.web.path = /auth
 * ultima-nexus.account.tokens.access-lifetime = 15m
 * ultima-nexus.account.bootstrap.username = admin
 * ultima-nexus.account.policy.keep-one-with-role = ADMIN
 * }
 *
 * @param  tokens    the lifetimes of the tokens and of the proof of a sign-in.
 * @param  backoff   the lock applied after repeated failures.
 * @param  codes     the lifetimes of the mailed codes.
 * @param  hashing   the cost of the password hash.
 * @param  policy    the default account policy, replaced by an {@code AccountPolicy} bean.
 * @param  bootstrap the first administrator.
 * @param  web       the routes and cookies.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@ConfigurationProperties(prefix = AccountProperties.PREFIX)
public record AccountProperties(
    @DefaultValue Tokens tokens, @DefaultValue Backoff backoff, @DefaultValue Codes codes,
    @DefaultValue Hashing hashing, @DefaultValue Policy policy, @DefaultValue Bootstrap bootstrap,
    @DefaultValue Web web) {

    /** The property prefix. */
    public static final String PREFIX = "ultima-nexus.account";

    /** The default of a switch that is on. */
    private static final String ON = "true";

    /**
     * The lifetimes of the tokens.
     *
     * @param accessLifetime        how long an access token stays valid.
     * @param refreshIdleLifetime   how long a refresh token stays valid without being used.
     * @param refreshFamilyLifetime the absolute lifetime of a sign-in, whatever its activity.
     * @param stepUpMaxAge          how recent a sign-in must be for a sensitive action.
     * @param claimCacheTtl         how long a session generation read from the database is believed; bounds how long
     *                              a revoked access token keeps working.
     */
    public record Tokens(
        @DefaultValue("15m") Duration accessLifetime, @DefaultValue("30d") Duration refreshIdleLifetime,
        @DefaultValue("90d") Duration refreshFamilyLifetime, @DefaultValue("5m") Duration stepUpMaxAge,
        @DefaultValue("5s") Duration claimCacheTtl) {}

    /**
     * The lock applied after repeated failures.
     *
     * @param freeAttempts how many failures are free.
     * @param base         the first lock.
     * @param cap          the longest lock.
     */
    public record Backoff(
        @DefaultValue("3") int freeAttempts, @DefaultValue("1s") Duration base, @DefaultValue("15m") Duration cap) {}

    /**
     * The lifetimes of the mailed codes.
     *
     * @param verification       an address confirmation.
     * @param passwordReset      a password reset.
     * @param passwordChange     a password change.
     * @param emailChange        an address change.
     * @param emailChangeReport  the revert of an address change.
     * @param resendInterval     the shortest time between two codes of one purpose for one account.
     * @param applicationMaximum the longest an application's own purpose (a code it issues itself, such as an
     *                           unsubscribe link) may work: 24 hours by default, at most 365 days; the purposes above
     *                           never exceed 24 hours. Out of that range fails start-up.
     */
    public record Codes(
        @DefaultValue("24h") Duration verification, @DefaultValue("30m") Duration passwordReset,
        @DefaultValue("15m") Duration passwordChange, @DefaultValue("1h") Duration emailChange,
        @DefaultValue("24h") Duration emailChangeReport, @DefaultValue("1m") Duration resendInterval,
        @DefaultValue("24h") Duration applicationMaximum) {}

    /**
     * The cost of the Argon2id hash; the module refuses a cost below the OWASP minimum.
     *
     * @param memoryKib   the memory, in KiB.
     * @param iterations  the iterations.
     * @param parallelism the lanes.
     */
    public record Hashing(
        @DefaultValue("19456") int memoryKib, @DefaultValue("2") int iterations, @DefaultValue("1") int parallelism) {}

    /**
     * The default account policy.
     *
     * @param defaultRoles       the roles a registering account is granted.
     * @param registrationOpen   whether anyone may register.
     * @param emaillessFederated whether a federated sign-in without a verified address creates an emailless account
     *                           instead of being refused; off by default.
     * @param passwordMinScore   the guessability score, 0 to 4, a new password must reach; the default 3 refuses
     *                           fifteen plain lower-case letters and accepts eighteen; 0 switches the gate off; a
     *                           value outside 0 to 4 fails start-up.
     * @param keepOneWithRole    a role of which one active holder must always remain: deleting the last active account
     *                           that holds it is refused with {@code 409} under the code {@code last_administrator},
     *                           by a guard of the module that applies whatever {@code AccountPolicy} bean is declared.
     *                           Absent means no such rule; set but blank fails start-up.
     */
    public record Policy(
        @DefaultValue("USER") Set<String> defaultRoles, @DefaultValue(ON) boolean registrationOpen,
        boolean emaillessFederated, @DefaultValue("3") int passwordMinScore, @Nullable String keepOneWithRole) {

        /**
         * Canonical constructor copying the roles.
         *
         * @param defaultRoles       the roles a registering account is granted.
         * @param registrationOpen   whether anyone may register.
         * @param emaillessFederated whether a federated sign-in without a verified address creates an emailless
         *                           account.
         * @param passwordMinScore   the guessability score a new password must reach.
         * @param keepOneWithRole    the role of which one active holder must remain, if any.
         */
        public Policy {

            defaultRoles = Collections.unmodifiableSet(new LinkedHashSet<>(defaultRoles));
        }
    }

    /**
     * The first administrator, created while there are no accounts.
     *
     * @param username the username; none means no administrator is created.
     * @param email    the address, taken as confirmed.
     * @param password the password; supply it from the environment, not a committed file.
     * @param roles    the roles.
     * @param timeout  the longest the start-up waits for the check and the creation.
     */
    public record Bootstrap(
        @Nullable String username, @Nullable String email, @Nullable String password,
        @DefaultValue("ADMIN") Set<String> roles, @DefaultValue("60s") Duration timeout) {

        /**
         * Canonical constructor copying the roles.
         *
         * @param username the username.
         * @param email    the address.
         * @param password the password.
         * @param roles    the roles.
         * @param timeout  the longest the start-up waits.
         */
        public Bootstrap {

            roles = Collections.unmodifiableSet(new LinkedHashSet<>(roles));
        }

        @Override
        public String toString() {

            return "Bootstrap[username=" + username + "]";
        }
    }

    /**
     * The routes and cookies.
     *
     * @param path          where the routes are mounted, relative to the API prefix.
     * @param refreshCookie the name of the browser's refresh cookie.
     * @param secureCookies whether the cookies are {@code Secure}.
     * @param callTimeout   the longest a servlet request waits for a service of the module before it is answered
     *                      {@code 503}; the reactive routes never hold a thread and ignore it.
     * @param rateLimit     the per-address limit on the routes.
     */
    public record Web(
        @DefaultValue("/auth") String path, @DefaultValue("__Secure-refresh_token") String refreshCookie,
        @DefaultValue(ON) boolean secureCookies, @DefaultValue("30s") Duration callTimeout,
        @DefaultValue RateLimit rateLimit) {}

    /**
     * The per-address limit on the routes.
     *
     * @param enabled whether the routes are limited.
     * @param limit   the rate, such as {@code 20/minute}.
     * @param burst   the extra requests a client may spend at once.
     */
    public record RateLimit(
        @DefaultValue(ON) boolean enabled, @DefaultValue("20/minute") String limit, @DefaultValue("0") int burst) {}
}
