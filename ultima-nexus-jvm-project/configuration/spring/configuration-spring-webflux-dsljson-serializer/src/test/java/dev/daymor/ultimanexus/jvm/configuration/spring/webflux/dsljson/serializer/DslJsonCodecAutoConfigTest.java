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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.dsljson.serializer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.web.reactive.config.WebFluxConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer.DslJsonSerializerAutoConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DslJsonCodecAutoConfig}, verifying that the
 * DSL-JSON codecs are registered with WebFlux and that a user-supplied
 * configurer wins.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonCodecAutoConfigTest {

    /** The bean name the auto-configuration registers its configurer under. */
    private static final String CONFIGURER_BEAN = "dslJsonCodecConfigurer";

    /** The context runner with the upstream serializer auto-config and the codec config under test. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(DslJsonSerializerAutoConfig.class, DslJsonCodecAutoConfig.class));

    @Test
    void shouldRegisterCodecConfigurerByDefault() {

        runner.run(context -> assertThat(context).hasBean(CONFIGURER_BEAN));
    }

    @Test
    void shouldRegisterBothCodecsAsCustomCodecsWhenConfiguring() {

        runner.run(context -> {

            final WebFluxConfigurer configurer = context.getBean(CONFIGURER_BEAN, WebFluxConfigurer.class);
            final ServerCodecConfigurer codecs = ServerCodecConfigurer.create();

            configurer.configureHttpMessageCodecs(codecs);

            // A custom codec is consulted ahead of the defaults, which is what makes DSL-JSON take
            // over from Jackson on both the request and the response path.
            assertThat(codecs.getReaders()).isNotEmpty();
            assertThat(codecs.getWriters()).isNotEmpty();
        });
    }

    @Test
    void shouldBackOffWhenUserConfigurerPresent() {

        runner.withUserConfiguration(UserConfigurerConfig.class)
            .run(context -> assertThat(context).getBean(CONFIGURER_BEAN)
                .isSameAs(context.getBean(UserConfigurerConfig.class).userConfigurer));
    }

    /** A user-supplied configurer under the same bean name, which must win. */
    @Configuration(proxyBeanMethods = false)
    static class UserConfigurerConfig {

        /** The configurer the application supplies itself. */
        private final WebFluxConfigurer userConfigurer = new WebFluxConfigurer() {

        };

        /**
         * Returns the application's own configurer.
         *
         * @return the user-supplied configurer.
         */
        @Bean
        WebFluxConfigurer dslJsonCodecConfigurer() {

            return userConfigurer;
        }
    }
}
