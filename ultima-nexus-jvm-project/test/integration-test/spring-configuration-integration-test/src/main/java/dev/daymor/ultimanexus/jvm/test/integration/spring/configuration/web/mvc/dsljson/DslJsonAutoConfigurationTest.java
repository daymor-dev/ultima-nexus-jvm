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

package dev.daymor.ultimanexus.jvm.test.integration.spring.configuration.web.mvc.dsljson;

import java.util.List;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.dsljson.serializer.DslJsonHttpMessageConverterAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.dsljson.serializer.DslJsonAutoConfiguration;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for
 * {@link DslJsonAutoConfiguration}.
 *
 * <p>
 * Implement this interface in your test class to verify that the
 * DSL-JSON MVC auto-configuration registers a
 * {@link WebMvcConfigurer} bean that plugs
 * {@code DslJsonHttpMessageConverter} into Spring MVC. Override
 * {@link #getContextRunner()} to customise the
 * {@link WebApplicationContextRunner}.
 * </p>
 *
 * {@snippet :
 * class DslJsonAutoConfigurationIT implements DslJsonAutoConfigurationTest {
 *
 *     // Uses the default WebApplicationContextRunner
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonAutoConfiguration
 * @since  0.9.0
 */
public interface DslJsonAutoConfigurationTest {

    /**
     * Returns the {@link WebApplicationContextRunner}
     * pre-configured with the full DSL-JSON auto-configuration
     * chain.
     *
     * @return The configured runner.
     */
    default WebApplicationContextRunner getContextRunner() {

        return new WebApplicationContextRunner()
            .withConfiguration(
                AutoConfigurations.of(DslJsonHttpMessageConverterAutoConfig.class, DslJsonAutoConfiguration.class))
            .withUserConfiguration(SerializerConfig.class);
    }

    @Test
    @DisplayName("Should register WebMvcConfigurer when" + " converter is present")
    default void shouldRegisterWebMvcConfigurerWhenConverterPresent() {

        getContextRunner().run(context -> {

            assertThat(context).hasSingleBean(DslJsonAutoConfiguration.class);
            assertThat(context.getBean(DslJsonAutoConfiguration.class)).isInstanceOf(WebMvcConfigurer.class);
        });
    }

    @Test
    @DisplayName("Should fail when converter bean is absent")
    default void shouldFailWhenConverterBeanAbsent() {

        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(DslJsonAutoConfiguration.class))
            .run(context -> assertThat(context).hasFailed());
    }

    /**
     * Configuration that provides a {@link DslJsonSerializer}
     * bean and an empty {@link DslJsonCustomizer} iterable so
     * the auto-configuration chain can resolve its dependencies.
     */
    @Configuration
    class SerializerConfig {

        /**
         * A {@link DslJsonSerializer} backed by a default
         * {@link DslJson} instance.
         *
         * @return The serializer instance.
         */
        @Bean
        DslJsonSerializer dslJsonSerializer() {

            return new DslJsonSerializer(new DslJson<>(Settings.withRuntime()));
        }

        /**
         * An empty list of DSL-JSON customizers.
         *
         * @return An empty customizer iterable.
         */
        @Bean
        Iterable<DslJsonCustomizer> dslJsonCustomizers() {

            return List.of();
        }
    }
}
