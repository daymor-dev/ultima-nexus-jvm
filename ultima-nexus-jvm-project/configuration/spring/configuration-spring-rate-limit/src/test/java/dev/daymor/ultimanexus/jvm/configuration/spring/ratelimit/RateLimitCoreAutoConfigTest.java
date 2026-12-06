/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit;

import java.util.List;

import io.github.bucket4j.Bucket;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitWindow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimits;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link RateLimitCoreAutoConfig} verifying the stack-neutral
 * bean registration outside any web application, the
 * {@code @ConditionalOnMissingBean} back-off when the application supplies its
 * own {@link BucketProvider}, the {@code ultima-nexus.rate-limit.enabled=false}
 * kill-switch, the Caffeine-default backend selection, the trusted-proxy rule
 * and the route limits gathered from properties and contributed beans.
 * Regression here would silently leave endpoints unthrottled on both web
 * stacks, or override a clustered Redis backend with the per-instance Caffeine
 * default.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RateLimitCoreAutoConfigTest {

    /** Custom API-key header used in the property-binding test. */
    private static final String CUSTOM_API_KEY_HEADER = "X-Key";

    /** The name the contributed route and the property route share. */
    private static final String AUTH_ROUTE = "auth";

    /** Where the {@code auth} route is configured. */
    private static final String AUTH_ROUTE_PREFIX = "ultima-nexus.rate-limit.routes.auth.";

    /** The rate the contributed route declares. */
    private static final long CONTRIBUTED_RATE = 20L;

    /** The rate the property route retunes it to. */
    private static final long CONFIGURED_RATE = 5L;

    /** Prefix the proxy address is built from, in a private range. */
    private static final String PROXY_PREFIX = "10.0.0.";

    /** A trusted proxy. */
    private static final String PROXY = PROXY_PREFIX + 1;

    /** The paths the property route limits. */
    private static final String AUTH_PATHS = "paths=/api/auth/**";

    /** Context runner under the framework auto-configuration, outside any web application. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(RateLimitCoreAutoConfig.class));

    @Test
    void shouldRegisterSharedBeansWhenEnabledImplicitly() {

        runner.run(context -> assertThat(context).hasSingleBean(BucketProvider.class)
            .hasSingleBean(ClientAddresses.class)
            .hasSingleBean(RouteRateLimits.class)
            .hasSingleBean(RateLimitThrottle.class));
    }

    @Test
    void shouldRegisterCaffeineProviderByDefault() {

        runner.run(
            context -> assertThat(context.getBean(BucketProvider.class)).isInstanceOf(CaffeineBucketProvider.class));
    }

    @Test
    void shouldBackOffWhenEnabledPropertyFalse() {

        runner.withPropertyValues("ultima-nexus.rate-limit.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(RateLimitCoreAutoConfig.class)
                .doesNotHaveBean(BucketProvider.class)
                .doesNotHaveBean(RouteRateLimits.class));
    }

    @Test
    void shouldRespectUserSuppliedBucketProviderBean() {

        runner.withUserConfiguration(UserProviderConfig.class).run(context -> {

            assertThat(context).hasSingleBean(BucketProvider.class);
            assertThat(context.getBean(BucketProvider.class)).isInstanceOf(NoopBucketProvider.class);
        });
    }

    @Test
    void shouldBindCustomHeaderProperties() {

        runner.withPropertyValues("ultima-nexus.rate-limit.headers.api-key=" + CUSTOM_API_KEY_HEADER).run(context -> {

            final RateLimitProperties properties = context.getBean(RateLimitProperties.class);
            assertThat(properties.headers().apiKey()).isEqualTo(CUSTOM_API_KEY_HEADER);
        });
    }

    @Test
    void shouldTrustNoProxyByDefault() {

        runner.run(context -> assertThat(context.getBean(ClientAddresses.class).trustedProxies()).isEmpty());
    }

    @Test
    void shouldTrustConfiguredProxies() {

        runner.withPropertyValues("ultima-nexus.rate-limit.trusted-proxies=" + PROXY)
            .run(context -> assertThat(context.getBean(ClientAddresses.class).trustedProxies()).containsExactly(PROXY));
    }

    @Test
    void shouldGatherContributedRouteLimits() {

        runner.withUserConfiguration(ContributedRouteConfig.class)
            .run(context -> assertThat(context.getBean(RouteRateLimits.class).routes()).singleElement()
                .satisfies(route -> assertThat(route.policy().refillTokens()).isEqualTo(CONTRIBUTED_RATE)));
    }

    @Test
    void shouldReplaceContributedRouteWithPropertyRouteOfSameName() {

        runner.withUserConfiguration(ContributedRouteConfig.class)
            .withPropertyValues(AUTH_ROUTE_PREFIX + AUTH_PATHS,
                AUTH_ROUTE_PREFIX + "limit=" + CONFIGURED_RATE + "/minute")
            .run(context -> assertThat(context.getBean(RouteRateLimits.class).routes()).singleElement()
                .satisfies(route -> assertThat(route.policy().refillTokens()).isEqualTo(CONFIGURED_RATE)));
    }

    @Test
    void shouldFailStartupWhenRouteLimitIsNoRateExpression() {

        runner.withPropertyValues(AUTH_ROUTE_PREFIX + AUTH_PATHS, AUTH_ROUTE_PREFIX + "limit=lots")
            .run(context -> assertThat(context).getFailure()
                .hasStackTraceContaining(AUTH_ROUTE_PREFIX + "limit 'lots' is not a rate"));
    }

    /** Supplies a user-defined {@link BucketProvider} exercising {@code @ConditionalOnMissingBean}. */
    @Configuration
    static class UserProviderConfig {

        @Bean
        BucketProvider userBucketProvider() {

            return new NoopBucketProvider();
        }
    }

    /** Contributes an {@code auth} route limit, as another module would. */
    @Configuration
    static class ContributedRouteConfig {

        @Bean
        RouteRateLimit contributedAuthRoute() {

            return new RouteRateLimit(AUTH_ROUTE, List.of("/auth/**"), new RateLimitPolicy(CONTRIBUTED_RATE,
                CONTRIBUTED_RATE, RateLimitWindow.MINUTE, RateLimitPolicy.ExceedAction.REJECT));
        }
    }

    /** No-op provider used as a fixture distinguishable from the framework default. */
    static final class NoopBucketProvider implements BucketProvider {

        @Override
        public Bucket resolveBucket(final String bucketKey, final RateLimitPolicy policy) {

            throw new UnsupportedOperationException("fixture");
        }
    }
}
