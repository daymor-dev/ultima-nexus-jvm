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

package dev.daymor.ultimanexus.jvm.configuration.spring.auditing;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.domain.ReactiveAuditorAware;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link SpringSecurityReactiveAuditorAwareAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringSecurityReactiveAuditorAwareAutoConfigTest {

    /** The author the user-provided override answers. */
    private static final String CUSTOM_AUDITOR = "custom-auditor";

    /** Property line that activates the JWT-claim-aware auditor. */
    private static final String CLAIM_PROPERTY = "ultima-nexus.security.auditor.claim=email";

    /** Runner pre-configured with both auto-configurations of the module. */
    private final ApplicationContextRunner contextRunner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations
            .of(SpringSecurityAuditorAwareAutoConfig.class, SpringSecurityReactiveAuditorAwareAutoConfig.class));

    @Test
    void shouldRegisterTheReactiveAuditorBesideTheBlockingOneWhenSpringSecurityIsOnTheClasspath() {

        contextRunner.run(context -> {

            assertThat(context).hasSingleBean(ReactiveAuditorAware.class);
            assertThat(context.getBean(ReactiveAuditorAware.class))
                .isInstanceOf(SpringSecurityReactiveAuditorAware.class);
            assertThat(context).hasSingleBean(AuditorAware.class);
        });
    }

    @Test
    void shouldBackOffWhenTheReactiveSecurityContextIsNotOnTheClasspath() {

        contextRunner.withClassLoader(new FilteredClassLoader(ReactiveSecurityContextHolder.class))
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveAuditorAware.class));
    }

    @Test
    void shouldBackOffWhenTheApplicationProvidesItsOwnReactiveAuditor() {

        contextRunner.withUserConfiguration(CustomReactiveAuditorConfig.class).run(context -> {

            assertThat(context).hasSingleBean(ReactiveAuditorAware.class);
            assertThat(context.getBean(ReactiveAuditorAware.class).getCurrentAuditor().block())
                .isEqualTo(CUSTOM_AUDITOR);
        });
    }

    @Test
    void shouldRegisterTheJwtClaimAuditorWhenClaimIsConfigured() {

        contextRunner.withPropertyValues(CLAIM_PROPERTY).run(context -> {

            assertThat(context).hasSingleBean(ReactiveAuditorAware.class);
            assertThat(context.getBean(ReactiveAuditorAware.class)).isInstanceOf(JwtClaimReactiveAuditorAware.class);
        });
    }

    @Test
    void shouldFallBackToPlainReactiveAuditorWhenJwtIsAbsentEvenWithClaim() {

        contextRunner.withClassLoader(new FilteredClassLoader(Jwt.class))
            .withPropertyValues(CLAIM_PROPERTY)
            .run(context -> assertThat(context.getBean(ReactiveAuditorAware.class))
                .isInstanceOf(SpringSecurityReactiveAuditorAware.class));
    }

    /**
     * User configuration that provides a custom {@link ReactiveAuditorAware} to exercise the back-off guard.
     */
    @Configuration(proxyBeanMethods = false)
    static class CustomReactiveAuditorConfig {

        /**
         * Returns an auditor that always resolves to the custom author.
         *
         * @return the user-provided reactive auditor.
         */
        @Bean
        ReactiveAuditorAware<String> customReactiveAuditor() {

            return () -> Mono.just(CUSTOM_AUDITOR);
        }
    }
}
