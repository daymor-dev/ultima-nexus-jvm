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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.dsljson.serializer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer.DslJsonSerializerAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.DslJsonHttpMessageConverter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.ProblemDetailDslJsonCustomizer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DslJsonHttpMessageConverterAutoConfig}
 * verifying converter registration, the
 * {@code @ConditionalOnMissingBean} back-off, and the
 * {@link ProblemDetailDslJsonCustomizer} wiring.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonHttpMessageConverterAutoConfigTest {

    /** The auto-context runner with both the upstream serializer auto-config and the converter under test. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner().withConfiguration(
        AutoConfigurations.of(DslJsonSerializerAutoConfig.class, DslJsonHttpMessageConverterAutoConfig.class));

    @Test
    void shouldRegisterMessageConverterByDefault() {

        runner.run(context -> assertThat(context).hasSingleBean(DslJsonHttpMessageConverter.class));
    }

    @Test
    void shouldRegisterProblemDetailCustomizerByDefault() {

        runner.run(context -> assertThat(context).hasSingleBean(ProblemDetailDslJsonCustomizer.class)
            .getBean(DslJsonCustomizer.class)
            .isInstanceOf(ProblemDetailDslJsonCustomizer.class));
    }

    @Test
    void shouldBackOffWhenUserMessageConverterPresent() {

        runner.withUserConfiguration(UserConverterConfig.class)
            .run(context -> assertThat(context).hasSingleBean(DslJsonHttpMessageConverter.class)
                .getBean(DslJsonHttpMessageConverter.class)
                .isSameAs(context.getBean(UserConverterConfig.class).converter));
    }

    /** Supplies a user-defined {@link DslJsonHttpMessageConverter} bean to verify the back-off path. */
    @Configuration
    static class UserConverterConfig {

        /** The user-supplied converter, exposed for identity assertions. */
        final DslJsonHttpMessageConverter converter;

        UserConverterConfig(final DslJsonSerializer serializer) {

            converter = new DslJsonHttpMessageConverter(serializer);
        }

        @Bean
        DslJsonHttpMessageConverter userConverter() {

            return converter;
        }
    }
}
