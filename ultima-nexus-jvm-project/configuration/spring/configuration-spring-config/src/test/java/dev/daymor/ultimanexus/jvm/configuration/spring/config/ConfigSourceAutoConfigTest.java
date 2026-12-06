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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.config.ConfigSourcePort;
import dev.daymor.ultimanexus.jvm.application.contract.config.MissingConfigurationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Boot-context tests proving the neutral configuration port resolves to the
 * application's Spring environment, sees the properties Spring resolved, and
 * backs off when the application supplies its own source.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConfigSourceAutoConfigTest {

    /** The configuration key under test. */
    private static final String KEY = "ultima-nexus.http.services.billing.base-url";

    /** The configured value. */
    private static final String VALUE = "https://billing.internal";

    /** Boot-context runner with the configuration auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ConfigSourceAutoConfig.class));

    @Test
    void shouldRegisterTheEnvironmentBackedSourceByDefault() {

        runner.run(context -> assertThat(context.getBean(ConfigSourcePort.class))
            .isInstanceOf(EnvironmentBackedConfigSource.class));
    }

    @Test
    void shouldReadThePropertySpringResolved() {

        runner.withPropertyValues(KEY + '=' + VALUE)
            .run(context -> assertThat(context.getBean(ConfigSourcePort.class).get(KEY)).contains(VALUE));
    }

    @Test
    void shouldReportNothingWhenThePropertyIsUnset() {

        runner.run(context -> assertThat(context.getBean(ConfigSourcePort.class).get(KEY)).isEmpty());
    }

    @Test
    void shouldFailWhenTheRequiredPropertyIsUnset() {

        runner.run(context -> {

            final ConfigSourcePort source = context.getBean(ConfigSourcePort.class);

            assertThatThrownBy(() -> source.require(KEY)).isInstanceOf(MissingConfigurationException.class)
                .hasMessageContaining(KEY);
        });
    }

    @Test
    void shouldBackOffWhenTheApplicationDeclaresItsOwnSource() {

        runner.withUserConfiguration(CustomSourceConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ConfigSourcePort.class).hasBean("customConfigSource"));
    }

    /**
     * Supplies an application-owned configuration source, which must win over
     * the framework default.
     */
    @Configuration
    static class CustomSourceConfig {

        @Bean
        ConfigSourcePort customConfigSource() {

            return key -> Optional.empty();
        }
    }
}
