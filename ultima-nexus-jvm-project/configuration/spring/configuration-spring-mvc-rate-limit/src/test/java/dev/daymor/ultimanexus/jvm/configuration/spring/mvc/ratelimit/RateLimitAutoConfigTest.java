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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit.RateLimitCoreAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitInterceptor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitKeyResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitProblemWriter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link RateLimitAutoConfig} verifying that a servlet
 * application receives the interceptor, key resolver, problem writer and
 * route filter on top of the shared beans of {@link RateLimitCoreAutoConfig},
 * that the {@code ultima-nexus.rate-limit.enabled=false} kill-switch removes
 * them, and that nothing servlet-specific is registered outside a servlet
 * application. Regression here would silently leave servlet endpoints
 * unthrottled, or push servlet beans into a context that cannot serve them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RateLimitAutoConfigTest {

    /** The auto-configurations a servlet application picks up, shared half first. */
    private static final AutoConfigurations RATE_LIMIT_AUTO_CONFIGURATIONS
        = AutoConfigurations.of(RateLimitCoreAutoConfig.class, RateLimitAutoConfig.class);

    /** Context runner under a servlet web application. */
    private final WebApplicationContextRunner runner
        = new WebApplicationContextRunner().withConfiguration(RATE_LIMIT_AUTO_CONFIGURATIONS);

    @Test
    void shouldRegisterServletBeansInServletApplication() {

        runner.run(context -> assertThat(context).hasSingleBean(RateLimitInterceptor.class)
            .hasSingleBean(RateLimitKeyResolver.class)
            .hasSingleBean(RateLimitProblemWriter.class)
            .hasSingleBean(WebMvcConfigurer.class)
            .hasSingleBean(BucketProvider.class));
    }

    @Test
    void shouldRegisterRouteFilterInServletApplication() {

        runner.run(context -> assertThat(context).hasSingleBean(FilterRegistrationBean.class));
    }

    @Test
    void shouldBackOffWhenEnabledPropertyFalse() {

        runner.withPropertyValues("ultima-nexus.rate-limit.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(RateLimitAutoConfig.class)
                .doesNotHaveBean(RateLimitInterceptor.class)
                .doesNotHaveBean(FilterRegistrationBean.class));
    }

    @Test
    void shouldRegisterNoServletBeanOutsideServletApplication() {

        new ApplicationContextRunner().withConfiguration(RATE_LIMIT_AUTO_CONFIGURATIONS)
            .run(context -> assertThat(context).doesNotHaveBean(RateLimitAutoConfig.class)
                .doesNotHaveBean(RateLimitInterceptor.class)
                .doesNotHaveBean(FilterRegistrationBean.class)
                .hasSingleBean(BucketProvider.class));
    }
}
