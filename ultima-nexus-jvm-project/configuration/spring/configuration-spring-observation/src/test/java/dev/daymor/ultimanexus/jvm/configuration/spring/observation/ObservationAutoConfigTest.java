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

package dev.daymor.ultimanexus.jvm.configuration.spring.observation;

import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.infrastructure.observation.FrameworkObservationConvention;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the aspect is wired only when an
 * {@link ObservationRegistry} is present, the convention is always
 * registered, both beans back off on user-supplied beans, and the
 * runtime toggle suppresses the auto-config.
 *
 * @author Malcolm Rozé
 */
class ObservationAutoConfigTest {

    /** Bean name the auto-config registers for the convention. */
    private static final String CONVENTION_BEAN = "ultimaNexusObservationConvention";

    /** Bean name the auto-config registers for the aspect. */
    private static final String ASPECT_BEAN = "ultimaNexusObservedAspect";

    /** Property toggling the framework observation wiring off. */
    private static final String DISABLED = "ultima-nexus.observability.enabled=false";

    /** Bean name the auto-config registers for the operation-selection predicate. */
    private static final String PREDICATE_BEAN = "ultimaNexusOperationObservationPredicate";

    /** Property selecting which operations to observe. */
    private static final String OPERATIONS = "ultima-nexus.observability.operations=save,deleteById";

    /** Boot-context runner pre-loaded with the observation auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ObservationAutoConfig.class));

    @Test
    void shouldRegisterAspectAndConventionWhenRegistryPresent() {

        runner.withUserConfiguration(RegistryConfig.class)
            .run(context -> assertThat(context).hasSingleBean(FrameworkObservationConvention.class)
                .hasBean(CONVENTION_BEAN)
                .hasBean(ASPECT_BEAN));
    }

    @Test
    void shouldProvideObservationRegistryWhenNonePresent() {

        runner.run(context -> assertThat(context).hasSingleBean(ObservationRegistry.class)
            .hasSingleBean(FrameworkObservationConvention.class)
            .hasBean(ASPECT_BEAN));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnObservationRegistry() {

        runner.withUserConfiguration(RegistryConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ObservationRegistry.class)
                .hasBean("observationRegistry")
                .doesNotHaveBean("ultimaNexusObservationRegistry"));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnConvention() {

        runner.withUserConfiguration(RegistryConfig.class, CustomConventionConfig.class)
            .run(context -> assertThat(context).hasSingleBean(FrameworkObservationConvention.class)
                .doesNotHaveBean(CONVENTION_BEAN)
                .hasBean("customConvention"));
    }

    @Test
    void shouldSuppressAutoConfigWhenDisabled() {

        runner.withUserConfiguration(RegistryConfig.class)
            .withPropertyValues(DISABLED)
            .run(context -> assertThat(context).doesNotHaveBean(FrameworkObservationConvention.class)
                .doesNotHaveBean(ASPECT_BEAN));
    }

    @Test
    void shouldNotRegisterPredicateWhenNoOperationsConfigured() {

        runner.withUserConfiguration(RegistryConfig.class)
            .run(context -> assertThat(context).doesNotHaveBean(OperationObservationPredicate.class));
    }

    @Test
    void shouldRegisterPredicateWhenOperationsConfigured() {

        runner.withUserConfiguration(RegistryConfig.class)
            .withPropertyValues(OPERATIONS)
            .run(context -> assertThat(context).hasSingleBean(OperationObservationPredicate.class)
                .hasBean(PREDICATE_BEAN));
    }

    @Configuration
    static class RegistryConfig {

        @Bean
        ObservationRegistry observationRegistry() {

            return ObservationRegistry.create();
        }
    }

    @Configuration
    static class CustomConventionConfig {

        @Bean
        FrameworkObservationConvention customConvention() {

            return new FrameworkObservationConvention();
        }
    }
}
