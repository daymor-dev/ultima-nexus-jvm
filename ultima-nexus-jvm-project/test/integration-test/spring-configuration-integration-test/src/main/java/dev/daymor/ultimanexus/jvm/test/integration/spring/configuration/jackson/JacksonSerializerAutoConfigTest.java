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

package dev.daymor.ultimanexus.jvm.test.integration.spring.configuration.jackson;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.configuration.spring.jackson.serializer.JacksonSerializerAutoConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for
 * {@link JacksonSerializerAutoConfig}.
 *
 * <p>
 * Implement this interface in your test class to verify that the
 * Jackson serializer auto-configuration registers a
 * {@link BaseSerializer BaseSerializer&lt;String&gt;} bean when a
 * {@link JsonMapper} is present and does not register when it
 * is absent. Override {@link #getContextRunner()} to customise
 * the {@link ApplicationContextRunner}.
 * </p>
 *
 * {@snippet :
 * class JacksonSerializerAutoConfigIT implements JacksonSerializerAutoConfigTest {
 *
 *     // Uses the default ApplicationContextRunner
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JacksonSerializerAutoConfig
 * @since  0.9.0
 */
public interface JacksonSerializerAutoConfigTest {

    /**
     * Returns the {@link ApplicationContextRunner} pre-configured
     * with {@link JacksonSerializerAutoConfig}.
     *
     * @return The configured runner.
     */
    default ApplicationContextRunner getContextRunner() {

        return new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JacksonSerializerAutoConfig.class));
    }

    @Test
    @DisplayName("Should register BaseSerializer when JsonMapper is present")
    default void shouldRegisterSerializerWhenJsonMapperPresent() {

        getContextRunner().withUserConfiguration(JsonMapperConfig.class)
            .run(context -> assertThat(context).hasSingleBean(BaseSerializer.class));
    }

    @Test
    @DisplayName("Should not register BaseSerializer when JsonMapper is absent")
    default void shouldNotRegisterSerializerWhenJsonMapperAbsent() {

        getContextRunner().run(context -> assertThat(context).doesNotHaveBean(BaseSerializer.class));
    }

    /**
     * Configuration that provides a {@link JsonMapper} bean.
     */
    @Configuration
    class JsonMapperConfig {

        /**
         * A JsonMapper bean.
         *
         * @return The JsonMapper instance.
         */
        @Bean
        JsonMapper jsonMapper() {

            return JsonMapper.builder().build();
        }
    }
}
