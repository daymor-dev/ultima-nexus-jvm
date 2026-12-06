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

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimits;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Binding tests for {@link RateLimitProperties}: the bucket retention bounds,
 * the throttle cap every enforcement point shares, and the exceed action a
 * route declared in properties carries.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RateLimitPropertiesTest {

    /** How many buckets the in-memory backend holds by default. */
    private static final long DEFAULT_BUCKET_COUNT = 100_000L;

    /** Prefix of the route every route case declares. */
    private static final String ROUTE_PREFIX = "ultima-nexus.rate-limit.routes.auth.";

    /** The route's paths. */
    private static final String ROUTE_PATHS = ROUTE_PREFIX + "paths=/api/auth/**";

    /** The route's rate. */
    private static final String ROUTE_LIMIT = ROUTE_PREFIX + "limit=20/minute";

    /** Context runner under the framework auto-configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(RateLimitCoreAutoConfig.class));

    @Test
    void shouldBindBucketDefaults() {

        runner.run(context -> {

            final RateLimitProperties.Buckets buckets = context.getBean(RateLimitProperties.class).buckets();
            assertThat(buckets.maxIdle()).isEqualTo(Duration.ofHours(1));
            assertThat(buckets.maxCount()).isEqualTo(DEFAULT_BUCKET_COUNT);
        });
    }

    @Test
    void shouldFailStartupWhenBucketCountIsBelowOne() {

        runner.withPropertyValues("ultima-nexus.rate-limit.buckets.max-count=0")
            .run(context -> assertThat(context).getFailure()
                .hasStackTraceContaining("ultima-nexus.rate-limit.buckets.max-count must be at least 1"));
    }

    @Test
    void shouldRegisterDefaultThrottleCap() {

        runner.run(context -> assertThat(context.getBean(RateLimitThrottle.class).maxWait())
            .isEqualTo(RateLimitThrottle.DEFAULT_MAX_WAIT));
    }

    @Test
    void shouldBindConfiguredThrottleCap() {

        runner.withPropertyValues("ultima-nexus.rate-limit.throttle.max-wait=PT2S")
            .run(context -> assertThat(context.getBean(RateLimitThrottle.class).maxWait())
                .isEqualTo(Duration.ofSeconds(2)));
    }

    @Test
    void shouldRejectOnRouteByDefault() {

        runner.withPropertyValues(ROUTE_PATHS, ROUTE_LIMIT)
            .run(context -> assertThat(context.getBean(RouteRateLimits.class).routes()).singleElement()
                .satisfies(
                    route -> assertThat(route.policy().onExceed()).isEqualTo(RateLimitPolicy.ExceedAction.REJECT)));
    }

    @Test
    void shouldBindThrottleOnRoute() {

        runner.withPropertyValues(ROUTE_PATHS, ROUTE_LIMIT, ROUTE_PREFIX + "on-exceed=throttle")
            .run(context -> assertThat(context.getBean(RouteRateLimits.class).routes()).singleElement()
                .satisfies(
                    route -> assertThat(route.policy().onExceed()).isEqualTo(RateLimitPolicy.ExceedAction.THROTTLE)));
    }
}
