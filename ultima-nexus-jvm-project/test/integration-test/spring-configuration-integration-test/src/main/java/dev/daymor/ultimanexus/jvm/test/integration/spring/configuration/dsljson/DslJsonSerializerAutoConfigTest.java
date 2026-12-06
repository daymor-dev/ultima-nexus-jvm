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

package dev.daymor.ultimanexus.jvm.test.integration.spring.configuration.dsljson;

import java.util.List;

import com.dslplatform.json.DslJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer.DslJsonSerializerAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for
 * {@link DslJsonSerializerAutoConfig}.
 *
 * <p>
 * Implement this interface in your test class to verify that the
 * DSL-JSON serializer auto-configuration registers the expected
 * beans and backs off when custom beans are provided. Override
 * {@link #getContextRunner()} to customise the
 * {@link ApplicationContextRunner}.
 * </p>
 *
 * {@snippet :
 * class DslJsonSerializerAutoConfigIT implements DslJsonSerializerAutoConfigTest {
 *
 *     // Uses the default ApplicationContextRunner
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonSerializerAutoConfig
 * @since  0.9.0
 */
public interface DslJsonSerializerAutoConfigTest {

    /**
     * Returns the {@link ApplicationContextRunner} pre-configured
     * with {@link DslJsonSerializerAutoConfig} and an empty
     * {@link DslJsonCustomizer} collection.
     *
     * @return The configured runner.
     */
    default ApplicationContextRunner getContextRunner() {

        return new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DslJsonSerializerAutoConfig.class))
            .withUserConfiguration(EmptyCustomizersConfig.class);
    }

    @Test
    @DisplayName("Should register DslJson bean")
    default void shouldRegisterDslJsonBean() {

        getContextRunner().run(context -> assertThat(context).hasSingleBean(DslJson.class));
    }

    @Test
    @DisplayName("Should register BaseSerializer bean")
    default void shouldRegisterBaseSerializerBean() {

        getContextRunner().run(context -> {

            assertThat(context).hasSingleBean(BaseSerializer.class);
            assertThat(context.getBean(BaseSerializer.class)).isInstanceOf(DslJsonSerializer.class);
        });
    }

    @Test
    @DisplayName("Should back off when custom DslJson bean is" + " provided")
    default void shouldBackOffWhenCustomDslJsonBeanProvided() {

        getContextRunner().withUserConfiguration(CustomDslJsonConfig.class).run(context -> {

            assertThat(context).hasSingleBean(DslJson.class);
            assertThat(context).hasBean("customDslJson");
        });
    }

    @Test
    @DisplayName("Should back off when custom BaseSerializer bean" + " is provided")
    default void shouldBackOffWhenCustomSerializerBeanProvided() {

        getContextRunner().withUserConfiguration(CustomSerializerConfig.class).run(context -> {

            assertThat(context).hasSingleBean(BaseSerializer.class);
            assertThat(context).hasBean("customSerializer");
        });
    }

    /**
     * Configuration that provides an empty
     * {@link DslJsonCustomizer} iterable so the
     * auto-configuration can resolve the
     * {@code Iterable<DslJsonCustomizer>} dependency.
     */
    @Configuration
    class EmptyCustomizersConfig {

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

    /**
     * Configuration that provides a custom {@link DslJson} bean.
     */
    @Configuration
    class CustomDslJsonConfig {

        /**
         * A custom DslJson bean.
         *
         * @return The custom DslJson instance.
         */
        @Bean
        DslJson<Object> customDslJson() {

            return new DslJson<>();
        }
    }

    /**
     * Configuration that provides a custom
     * {@link BaseSerializer} bean.
     */
    @Configuration
    class CustomSerializerConfig {

        /**
         * A custom serializer bean.
         *
         * @return The custom serializer instance.
         */
        @Bean
        @SuppressWarnings("unchecked")
        BaseSerializer<byte[]> customSerializer() {

            return new DslJsonSerializer();
        }
    }
}
