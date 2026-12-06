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

package dev.daymor.ultimanexus.jvm.configuration.spring.deprecation;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation.DeprecationHeaderInterceptor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation.DeprecationWebMvcConfigurer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link DeprecationAutoConfig} verifying default
 * bean registration of the framework's
 * {@link DeprecationHeaderInterceptor} and its
 * {@link WebMvcConfigurer} adapter, the
 * {@code @ConditionalOnMissingBean} back-off when the application
 * supplies its own beans, and the
 * {@code ultima-nexus.openapi.deprecation.enabled=false} kill-switch.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DeprecationAutoConfigTest {

    /** The unrestricted context runner with framework auto-config only. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(DeprecationAutoConfig.class));

    @Test
    void shouldRegisterDefaultBeansWhenEnabledImplicitly() {

        runner.run(context -> assertThat(context).hasSingleBean(DeprecationHeaderInterceptor.class)
            .hasSingleBean(DeprecationWebMvcConfigurer.class));
    }

    @Test
    void shouldRegisterDefaultBeansWhenEnabledExplicitly() {

        runner.withPropertyValues("ultima-nexus.openapi.deprecation.enabled=true")
            .run(context -> assertThat(context).hasSingleBean(DeprecationHeaderInterceptor.class)
                .hasSingleBean(DeprecationWebMvcConfigurer.class));
    }

    @Test
    void shouldBackOffWhenEnabledPropertyFalse() {

        runner.withPropertyValues("ultima-nexus.openapi.deprecation.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(DeprecationAutoConfig.class)
                .doesNotHaveBean(DeprecationHeaderInterceptor.class)
                .doesNotHaveBean(DeprecationWebMvcConfigurer.class));
    }

    @Test
    void shouldRespectUserSuppliedInterceptorBean() {

        runner.withUserConfiguration(UserSuppliedInterceptorConfig.class).run(context -> {

            assertThat(context).hasSingleBean(DeprecationHeaderInterceptor.class);
            assertThat(context.getBean(DeprecationHeaderInterceptor.class))
                .isSameAs(context.getBean("userDeprecationInterceptor"));
        });
    }

    @Test
    void shouldRespectUserSuppliedConfigurerBean() {

        runner.withUserConfiguration(UserSuppliedConfigurerConfig.class).run(context -> {

            assertThat(context).hasSingleBean(DeprecationWebMvcConfigurer.class);
            assertThat(context.getBean(DeprecationWebMvcConfigurer.class))
                .isSameAs(context.getBean("userDeprecationWebMvcConfigurer"));
        });
    }

    /** Supplies a user-defined {@link DeprecationHeaderInterceptor} bean. */
    @Configuration
    static class UserSuppliedInterceptorConfig {

        @Bean
        DeprecationHeaderInterceptor userDeprecationInterceptor() {

            return new DeprecationHeaderInterceptor();
        }
    }

    /** Supplies a user-defined {@link DeprecationWebMvcConfigurer} bean. */
    @Configuration
    static class UserSuppliedConfigurerConfig {

        @Bean
        DeprecationHeaderInterceptor userDeprecationInterceptor() {

            return new DeprecationHeaderInterceptor();
        }

        @Bean
        DeprecationWebMvcConfigurer userDeprecationWebMvcConfigurer(final DeprecationHeaderInterceptor interceptor) {

            return new DeprecationWebMvcConfigurer(interceptor);
        }
    }
}
