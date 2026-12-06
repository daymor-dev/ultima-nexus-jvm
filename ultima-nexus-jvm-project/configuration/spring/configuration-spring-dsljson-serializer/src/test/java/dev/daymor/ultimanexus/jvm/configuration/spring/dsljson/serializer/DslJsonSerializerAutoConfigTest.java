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

package dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer;

import com.dslplatform.json.DslJson;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link DslJsonSerializerAutoConfig} verifying
 * the default-bean wiring, the customizer-chain invocation, and
 * the {@code @ConditionalOnMissingBean} back-off paths.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonSerializerAutoConfigTest {

    /** The auto-context runner with the auto-config under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(DslJsonSerializerAutoConfig.class));

    @Test
    void shouldRegisterDslJsonAndSerializerByDefault() {

        runner.run(context -> assertThat(context).hasSingleBean(DslJson.class)
            .hasSingleBean(BaseSerializer.class)
            .getBean(BaseSerializer.class)
            .isInstanceOf(DslJsonSerializer.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldApplyEveryCustomizerToDslJson() {

        runner.withUserConfiguration(CustomizerConfig.class).run(context -> {

            final DslJsonCustomizer customizer = context.getBean(DslJsonCustomizer.class);
            final DslJson<Object> dslJson = (DslJson<Object>) context.getBean(DslJson.class);
            then(customizer).should().customize(dslJson);
        });
    }

    @Test
    void shouldBackOffWhenUserDslJsonPresent() {

        runner.withUserConfiguration(UserDslJsonConfig.class)
            .run(context -> assertThat(context).hasSingleBean(DslJson.class)
                .getBean(DslJson.class)
                .isSameAs(context.getBean(UserDslJsonConfig.class).dslJson));
    }

    @Test
    void shouldBackOffWhenUserSerializerPresent() {

        runner.withUserConfiguration(UserSerializerConfig.class)
            .run(context -> assertThat(context).hasSingleBean(BaseSerializer.class)
                .getBean(BaseSerializer.class)
                .isNotInstanceOf(DslJsonSerializer.class));
    }

    /** Supplies a mock {@link DslJsonCustomizer} so the chain invocation can be verified. */
    @Configuration
    static class CustomizerConfig {

        @Bean
        DslJsonCustomizer customizer() {

            return mock(DslJsonCustomizer.class);
        }
    }

    /** Supplies a user-defined {@link DslJson} bean to verify the back-off path. */
    @Configuration
    static class UserDslJsonConfig {

        /** The user-supplied instance, exposed for identity assertions. */
        final DslJson<Object> dslJson = new DslJson<>();

        @Bean
        DslJson<Object> userDslJson() {

            return dslJson;
        }
    }

    /** Supplies a user-defined {@link BaseSerializer} bean to verify the back-off path. */
    @Configuration
    static class UserSerializerConfig {

        @Bean
        @SuppressWarnings("unchecked")
        BaseSerializer<byte[]> userSerializer() {

            return mock(BaseSerializer.class);
        }
    }
}
