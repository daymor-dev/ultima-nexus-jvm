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

package dev.daymor.ultimanexus.jvm.configuration.spring.validation;

import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandValidator;
import dev.daymor.ultimanexus.jvm.infrastructure.validation.BeanCommandValidator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the validator bean is registered by
 * default, can be overridden by a user bean, and is suppressed by
 * the runtime toggle.
 *
 * @author Malcolm Rozé
 */
class ValidationAutoConfigTest {

    /** Bean name used for the user-provided validator in the back-off test. */
    private static final String CUSTOM_VALIDATOR_BEAN = "customValidator";

    /** Bean name the auto-config registers for its default validator. */
    private static final String AUTO_CONFIG_VALIDATOR_BEAN = "ultimaNexusValidator";

    /** Boot-context runner pre-loaded with the validation auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ValidationAutoConfig.class));

    @Test
    void shouldRegisterValidatorWhenAutoConfigEnabled() {

        runner.run(context -> assertThat(context).hasSingleBean(Validator.class).hasBean(AUTO_CONFIG_VALIDATOR_BEAN));
    }

    @Test
    void shouldRegisterTheCommandValidatorOverTheApplicationValidator() {

        runner.run(
            context -> assertThat(context).getBean(CommandValidator.class).isInstanceOf(BeanCommandValidator.class));
    }

    @Test
    void shouldBuildTheCommandValidatorOverCustomValidatorToo() {

        runner.withUserConfiguration(CustomValidatorConfig.class)
            .run(context -> assertThat(context).hasSingleBean(CommandValidator.class));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnValidator() {

        runner.withUserConfiguration(CustomValidatorConfig.class)
            .run(context -> assertThat(context).hasSingleBean(Validator.class)
                .hasBean(CUSTOM_VALIDATOR_BEAN)
                .doesNotHaveBean(AUTO_CONFIG_VALIDATOR_BEAN));
    }

    @Test
    void shouldSkipRegistrationWhenToggleDisabled() {

        runner.withPropertyValues("ultima-nexus.validation.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(Validator.class)
                .doesNotHaveBean(AUTO_CONFIG_VALIDATOR_BEAN)
                .doesNotHaveBean(CommandValidator.class));
    }

    /**
     * User configuration that provides a custom {@link Validator}
     * to exercise the back-off guard.
     */
    @Configuration(proxyBeanMethods = false)
    static class CustomValidatorConfig {

        /**
         * Returns a Spring-bean-aware validator that the auto-config
         * must back off in favour of.
         *
         * @return the user-provided validator
         */
        @Bean(CUSTOM_VALIDATOR_BEAN)
        Validator customValidator() {

            return new LocalValidatorFactoryBean();
        }
    }
}
