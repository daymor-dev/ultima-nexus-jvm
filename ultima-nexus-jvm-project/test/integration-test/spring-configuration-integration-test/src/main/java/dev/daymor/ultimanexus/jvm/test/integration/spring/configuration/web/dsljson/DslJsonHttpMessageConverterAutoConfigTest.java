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

package dev.daymor.ultimanexus.jvm.test.integration.spring.configuration.web.dsljson;

import java.util.List;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.dsljson.serializer.DslJsonHttpMessageConverterAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.DslJsonHttpMessageConverter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for
 * {@link DslJsonHttpMessageConverterAutoConfig}.
 *
 * <p>
 * Implement this interface in your test class to verify that the
 * DSL-JSON HTTP message converter auto-configuration registers
 * a {@link DslJsonHttpMessageConverter} bean when the serializer
 * is available. Override {@link #getContextRunner()} to customise
 * the {@link ApplicationContextRunner}.
 * </p>
 *
 * {@snippet :
 * class DslJsonHttpMessageConverterAutoConfigIT implements DslJsonHttpMessageConverterAutoConfigTest {
 *
 *     // Uses the default ApplicationContextRunner
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonHttpMessageConverterAutoConfig
 * @since  0.9.0
 */
public interface DslJsonHttpMessageConverterAutoConfigTest {

    /**
     * Returns the {@link ApplicationContextRunner} pre-configured
     * with {@link DslJsonHttpMessageConverterAutoConfig} and a
     * {@link DslJsonSerializer} bean.
     *
     * @return The configured runner.
     */
    default ApplicationContextRunner getContextRunner() {

        return new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DslJsonHttpMessageConverterAutoConfig.class))
            .withUserConfiguration(SerializerConfig.class);
    }

    @Test
    @DisplayName("Should register DslJsonHttpMessageConverter" + " bean")
    default void shouldRegisterConverterBean() {

        getContextRunner().run(context -> assertThat(context).hasSingleBean(DslJsonHttpMessageConverter.class));
    }

    @Test
    @DisplayName("Should fail when serializer bean is absent")
    default void shouldFailWhenSerializerBeanAbsent() {

        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DslJsonHttpMessageConverterAutoConfig.class))
            .run(context -> assertThat(context).hasFailed());
    }

    /**
     * Configuration that provides a {@link DslJsonSerializer}
     * bean and an empty {@link DslJsonCustomizer} iterable so
     * the auto-configuration can resolve its dependencies.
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
