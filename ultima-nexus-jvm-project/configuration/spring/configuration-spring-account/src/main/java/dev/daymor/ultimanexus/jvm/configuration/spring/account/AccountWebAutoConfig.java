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

import java.util.List;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountWebSettings;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AuthCookies;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.CsrfExemption;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties;
import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.WebPathProperties;

/**
 * Mounts the account routes: the open paths, the anti-forgery exemption, the per-address rate limit and the
 * controllers of the web stack.
 *
 * <p>
 * The routes sit at {@code ultima-nexus.account.web.path} below the API prefix. The chain is told which are public;
 * every other account route needs the access token. The routes are exempt from the framework's anti-forgery token
 * because they defend themselves: a call that reaches a cookie is served only when the browser says it comes from the
 * page's own origin ({@code Sec-Fetch-Site: same-origin}), the cookies are {@code SameSite=Strict}, and a request
 * without that metadata cannot use a cookie at all. The framework's protection of every other route is untouched.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.account.AccountAutoConfig")
@ConditionalOnProperty(prefix = AccountProperties.PREFIX, name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties({
    AccountProperties.class, WebPathProperties.class, SecurityFilterChainProperties.class
})
@Import({
    AccountRateLimitConfig.class, AccountReactiveWebConfig.class, AccountMvcWebConfig.class,
    AccountProviderWebConfig.class
})
public class AccountWebAutoConfig {

    /**
     * Where the routes are mounted and how the cookies are issued.
     *
     * @param  properties the module's properties.
     * @param  path       the API prefix.
     * @param  chain      the chain's properties, naming the access cookie.
     * @return            the settings.
     */
    @Bean
    @ConditionalOnMissingBean
    public AccountWebSettings ultimaNexusAccountWebSettings(
        final AccountProperties properties, final WebPathProperties path, final SecurityFilterChainProperties chain) {

        final String prefix = path.resolvedApiPrefix();
        final AccountProperties.Web web = properties.web();
        String cookiePath = prefix;

        if (cookiePath.isEmpty()) {

            cookiePath = "/";
        }

        try {

            return new AccountWebSettings(prefix + web.path(), web.refreshCookie(), chain.jwt().bearerTokenCookie(),
                cookiePath, web.secureCookies(), properties.tokens().refreshIdleLifetime());
        } catch (final IllegalArgumentException unusable) {

            throw AccountRequirements.invalid(AccountProperties.PREFIX + ".web", unusable.getMessage(), unusable);
        }
    }

    /**
     * The cookies of a browser caller.
     *
     * @param  settings where the routes are mounted and how the cookies are named.
     * @return          the builder.
     */
    @Bean
    @ConditionalOnMissingBean
    public AuthCookies ultimaNexusAuthCookies(final AccountWebSettings settings) {

        return new AuthCookies(settings);
    }

    /**
     * Opens the routes that issue the credentials or are proved by a secret of their own.
     *
     * @param  settings where the routes are mounted.
     * @return          the contribution.
     */
    @Bean
    public PublicEndpointContribution ultimaNexusAccountRoutesArePublic(final AccountWebSettings settings) {

        return PublicEndpointContribution.atApplicationRoot(
            AccountRoutes.publicRoutes().stream().map(route -> settings.mountPath() + route).toList());
    }

    /**
     * Leaves the account routes to their own cross-site defence.
     *
     * @param  settings where the routes are mounted.
     * @return          the exemption.
     */
    @Bean
    public CsrfExemption ultimaNexusAccountRoutesDefendThemselves(final AccountWebSettings settings) {

        return () -> List.of(settings.mountPath() + AccountRoutes.ALL);
    }
}
