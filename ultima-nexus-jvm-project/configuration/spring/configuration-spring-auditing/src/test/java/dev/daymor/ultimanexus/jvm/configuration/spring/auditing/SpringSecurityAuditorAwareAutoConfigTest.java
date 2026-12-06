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

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link SpringSecurityAuditorAwareAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringSecurityAuditorAwareAutoConfigTest {

    /** Bean name of the user-provided override auditor. */
    private static final String CUSTOM_AUDITOR_BEAN = "customAuditor";

    /** Auditor value returned by the user-provided override. */
    private static final String CUSTOM_AUDITOR = "custom-auditor";

    /** Property line that activates the JWT-claim-aware auditor. */
    private static final String CLAIM_PROPERTY = "ultima-nexus.security.auditor.claim=email";

    /** Runner pre-configured with the auto-configuration under test. */
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SpringSecurityAuditorAwareAutoConfig.class));

    @Test
    void shouldRegisterDefaultAuditorAwareWhenSpringSecurityIsOnClasspath() {

        contextRunner.run(context -> {

            assertThat(context).hasSingleBean(AuditorAware.class);
            assertThat(context.getBean(AuditorAware.class)).isInstanceOf(SpringSecurityAuditorAware.class);
        });
    }

    @Test
    void shouldBackOffWhenSpringSecurityIsNotOnClasspath() {

        contextRunner.withClassLoader(new FilteredClassLoader(Authentication.class))
            .run(context -> assertThat(context).doesNotHaveBean(AuditorAware.class));
    }

    @Test
    void shouldBackOffWhenUserProvidesAuditorAwareBean() {

        contextRunner.withUserConfiguration(CustomAuditorConfig.class).run(context -> {

            assertThat(context).hasSingleBean(AuditorAware.class);
            assertThat(context).hasBean(CUSTOM_AUDITOR_BEAN);
            @SuppressWarnings("unchecked")
            final AuditorAware<String> auditor = (AuditorAware<String>) context.getBean(AuditorAware.class);
            assertThat(auditor.getCurrentAuditor()).contains(CUSTOM_AUDITOR);
        });
    }

    @Test
    void shouldRegisterJwtClaimAuditorWhenClaimPropertyIsSet() {

        contextRunner.withPropertyValues(CLAIM_PROPERTY).run(context -> {

            assertThat(context).hasSingleBean(AuditorAware.class);
            assertThat(context.getBean(AuditorAware.class)).isInstanceOf(JwtClaimAuditorAware.class);
        });
    }

    @Test
    void shouldFallBackToPlainAuditorWhenJwtClassIsAbsentEvenWithClaimSet() {

        contextRunner.withClassLoader(new FilteredClassLoader(Jwt.class))
            .withPropertyValues(CLAIM_PROPERTY)
            .run(context -> {

                assertThat(context).hasSingleBean(AuditorAware.class);
                assertThat(context.getBean(AuditorAware.class)).isInstanceOf(SpringSecurityAuditorAware.class);
            });
    }

    @Test
    void shouldRegisterPlainAuditorWhenClaimPropertyIsAbsent() {

        contextRunner.run(context -> {

            assertThat(context).hasSingleBean(AuditorAware.class);
            assertThat(context.getBean(AuditorAware.class)).isInstanceOf(SpringSecurityAuditorAware.class);
        });
    }

    /**
     * User configuration that provides a custom {@link AuditorAware}
     * to exercise the back-off guard.
     */
    @Configuration(proxyBeanMethods = false)
    static class CustomAuditorConfig {

        /**
         * Returns a trivial auditor that always resolves to
         * {@code CUSTOM_AUDITOR}.
         *
         * @return the user-provided auditor
         */
        @Bean(CUSTOM_AUDITOR_BEAN)
        AuditorAware<String> customAuditor() {

            return () -> Optional.of(CUSTOM_AUDITOR);
        }
    }
}
