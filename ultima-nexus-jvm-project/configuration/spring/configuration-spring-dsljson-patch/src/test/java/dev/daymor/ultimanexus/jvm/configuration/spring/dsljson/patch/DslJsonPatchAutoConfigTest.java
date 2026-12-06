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

package dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.patch;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.patch.DslJsonBodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link DslJsonPatchAutoConfig} verifying the
 * conditional-on-bean / conditional-on-missing-bean wiring.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonPatchAutoConfigTest {

    /** The auto-context runner with the auto-config under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(DslJsonPatchAutoConfig.class));

    @Test
    void shouldNotRegisterBodyDeserializerWithoutDslJson() {

        runner.run(context -> assertThat(context).doesNotHaveBean(BodyDeserializer.class));
    }

    @Test
    void shouldRegisterDslJsonBodyDeserializerWhenDslJsonPresent() {

        runner.withUserConfiguration(DslJsonConfig.class)
            .run(context -> assertThat(context).hasSingleBean(BodyDeserializer.class)
                .getBean(BodyDeserializer.class)
                .isInstanceOf(DslJsonBodyDeserializer.class));
    }

    @Test
    void shouldBackOffWhenUserBodyDeserializerPresent() {

        runner.withUserConfiguration(DslJsonConfig.class, UserBodyDeserializerConfig.class)
            .run(context -> assertThat(context).hasSingleBean(BodyDeserializer.class)
                .getBean(BodyDeserializer.class)
                .isNotInstanceOf(DslJsonBodyDeserializer.class));
    }

    /** Supplies a {@link DslJson} bean for the conditional-on-bean tests. */
    @Configuration
    static class DslJsonConfig {

        @Bean
        DslJson<Object> dslJson() {

            return new DslJson<>(Settings.withRuntime());
        }
    }

    /** Supplies a user {@link BodyDeserializer} bean to verify the back-off path. */
    @Configuration
    static class UserBodyDeserializerConfig {

        @Bean
        BodyDeserializer userBodyDeserializer() {

            return mock(BodyDeserializer.class);
        }
    }
}
