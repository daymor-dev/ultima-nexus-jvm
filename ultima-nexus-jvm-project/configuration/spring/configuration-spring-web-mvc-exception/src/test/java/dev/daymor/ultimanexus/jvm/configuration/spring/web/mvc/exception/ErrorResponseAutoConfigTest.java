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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.exception;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.CallBlockingAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseConfigurationProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the wiring of {@link ErrorResponseAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ErrorResponseAutoConfigTest {

    /** Property key bound by {@link ErrorResponseConfigurationProperties#baseUri()}. */
    private static final String BASE_URI_PROPERTY = "ultima-nexus.errors.base-uri";

    /** Sample base URI used when verifying property-to-record binding. */
    private static final String SAMPLE_BASE_URI = "https://docs.example.com/errors/";

    /** The Spring Boot test-runner used to assert auto-configuration wiring. */
    private final ApplicationContextRunner contextRunner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ErrorResponseAutoConfig.class));

    @Test
    void shouldRegisterResolverAndFactoryWhenAutoConfigApplied() {

        contextRunner.run(context -> {

            assertThat(context).hasSingleBean(ProblemTypeResolver.class);
            assertThat(context).hasSingleBean(ValidationProblemDetailFactory.class);
            assertThat(context).hasSingleBean(ErrorResponseConfigurationProperties.class);
        });
    }

    @Test
    void shouldRegisterTheCallBlockingAdvice() {

        contextRunner.run(context -> assertThat(context).hasSingleBean(CallBlockingAdvice.class));
    }

    @Test
    void shouldBindBaseUriFromPropertyWhenSet() {

        contextRunner.withPropertyValues(BASE_URI_PROPERTY + "=" + SAMPLE_BASE_URI).run(context -> {

            final ErrorResponseConfigurationProperties properties
                = context.getBean(ErrorResponseConfigurationProperties.class);
            assertThat(properties.baseUri()).isEqualTo(SAMPLE_BASE_URI);
        });
    }

    @Test
    void shouldDefaultBaseUriToNullWhenPropertyMissing() {

        contextRunner.run(context -> {

            final ErrorResponseConfigurationProperties properties
                = context.getBean(ErrorResponseConfigurationProperties.class);
            assertThat(properties.baseUri()).isNull();
        });
    }
}
