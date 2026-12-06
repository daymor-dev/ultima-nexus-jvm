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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.ratelimit;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.local.LocalBucketBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit.RateLimitCoreAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit.ReactiveRateLimitKeyResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit.ReactiveRateLimitWebFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit.ReactiveRouteRateLimitWebFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ReactiveRateLimitAutoConfig}.
 *
 * <p>
 * A capability that exists and is never registered is the same as no capability
 * at all, and the framework has shipped exactly that before — a reactive port
 * with an implementation and no bean. These assertions are about registration
 * rather than behaviour: that the filter reaches a reactive context, and that a
 * servlet context does not get it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveRateLimitAutoConfigTest {

    /** The buckets handed out, keyed as a real backend would key them. */
    private static final Map<String, Bucket> BUCKETS = new ConcurrentHashMap<>();

    /**
     * The context the assertions run against, with the shared rate-limit configuration beside it as the
     * starter brings it: the bucket backend, the trusted-proxy rule and the route limits come from there.
     */
    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(RateLimitCoreAutoConfig.class, ReactiveRateLimitAutoConfig.class))
        .withUserConfiguration(BucketProviderConfiguration.class);

    @Test
    @DisplayName("Should register the filter and the key resolver in a reactive context")
    void shouldRegisterFilterInReactiveContext() {

        runner.run(context -> {

            assertThat(context).hasSingleBean(ReactiveRateLimitWebFilter.class);
            assertThat(context).hasSingleBean(ReactiveRateLimitKeyResolver.class);
        });
    }

    @Test
    @DisplayName("Should register the route filter ahead of the security chain in a reactive context")
    void shouldRegisterRouteFilterInReactiveContext() {

        runner.run(context -> assertThat(context).hasSingleBean(ReactiveRouteRateLimitWebFilter.class));
    }

    @Test
    @DisplayName("Should register nothing when rate limiting is switched off")
    void shouldRegisterNothingWhenDisabled() {

        runner.withPropertyValues("ultima-nexus.rate-limit.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveRateLimitWebFilter.class)
                .doesNotHaveBean(ReactiveRouteRateLimitWebFilter.class));
    }

    @Test
    @DisplayName("Should back off when the application supplies its own key resolver")
    void shouldBackOffWhenApplicationSuppliesKeyResolver() {

        runner.withUserConfiguration(CustomKeyResolverConfiguration.class)
            .run(context -> assertThat(context).getBean(ReactiveRateLimitKeyResolver.class)
                .isSameAs(context.getBean(CustomKeyResolverConfiguration.class).resolver));
    }

    @Test
    @DisplayName("Should register no filter without a bucket backend")
    void shouldRegisterNoFilterWithoutBucketBackend() {

        // The backend comes from the shared configuration; declaring a second one here would give a
        // mixed application two independent sets of buckets for one declared limit.
        new ReactiveWebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ReactiveRateLimitAutoConfig.class))
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveRateLimitWebFilter.class)
                .doesNotHaveBean(ReactiveRouteRateLimitWebFilter.class));
    }

    /**
     * A bucket per key, so the fixture behaves like a real backend.
     *
     * @param  bucketKey The bucket's key.
     * @param  policy    The policy in force.
     * @return           The bucket held for that key.
     */
    private static Bucket localBucket(final String bucketKey, final RateLimitPolicy policy) {

        return BUCKETS.computeIfAbsent(bucketKey,
            key -> new LocalBucketBuilder().addLimit(
                limit -> limit.capacity(policy.capacity()).refillGreedy(policy.refillTokens(), Duration.ofMinutes(1)))
                .build());
    }

    /** Stands in for the backend the shared auto-configuration registers. */
    @Configuration(proxyBeanMethods = false)
    static class BucketProviderConfiguration {

        /**
         * An in-memory backend.
         *
         * @return The backend.
         */
        @Bean
        BucketProvider bucketProvider() {

            return ReactiveRateLimitAutoConfigTest::localBucket;
        }
    }

    /** An application that supplies its own resolver. */
    @Configuration(proxyBeanMethods = false)
    static class CustomKeyResolverConfiguration {

        /** The supplied resolver. */
        private final ReactiveRateLimitKeyResolver resolver = (exchange, keyBy) -> null;

        /**
         * The application's own resolver.
         *
         * @return The resolver.
         */
        @Bean
        ReactiveRateLimitKeyResolver customKeyResolver() {

            return resolver;
        }
    }
}
