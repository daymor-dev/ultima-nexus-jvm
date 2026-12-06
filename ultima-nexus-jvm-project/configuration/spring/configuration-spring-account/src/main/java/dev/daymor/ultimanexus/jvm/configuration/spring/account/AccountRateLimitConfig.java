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

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountWebSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;

/**
 * The per-address limit on the account routes, contributed to the framework's rate-limit module when it is present.
 *
 * <p>
 * The backoff of an account counts failures against that account only, so one address trying a password against many
 * accounts is never slowed by it. This limit counts per client address instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(RouteRateLimit.class)
@ConditionalOnProperty(prefix = AccountProperties.PREFIX + ".web.rate-limit", name = "enabled", matchIfMissing = true)
class AccountRateLimitConfig {

    /** The name the limit is counted and overridden under. */
    static final String ROUTE_NAME = "account";

    /**
     * Limits every account route per client address.
     *
     * @param  properties the module's properties.
     * @param  settings   where the routes are mounted.
     * @return            the limit.
     */
    @Bean
    RouteRateLimit ultimaNexusAccountRateLimit(final AccountProperties properties, final AccountWebSettings settings) {

        final AccountProperties.RateLimit limit = properties.web().rateLimit();
        final RateLimitPolicy policy = RateLimitPolicy.parse(limit.limit(), limit.burst(), null);

        if (policy == null) {

            throw AccountRequirements.invalid(AccountProperties.PREFIX + ".web.rate-limit.limit",
                "'"
                    + limit.limit()
                    + "' is not a rate: use <count>/<window>, such as 20/minute, with a window of"
                    + " second, minute, hour or day",
                null);
        }
        return new RouteRateLimit(ROUTE_NAME, List.of(settings.mountPath() + AccountRoutes.ALL), policy);
    }
}
