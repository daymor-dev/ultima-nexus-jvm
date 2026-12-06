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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.runtime;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PersistenceRuntimeWrapperPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PersistenceRuntimeWrapperPostProcessorTest {

    /** The literal {@code ultima-nexus.persistence.schema-mode}. */
    private static final String KEY_SCHEMA_MODE = "ultima-nexus.persistence.schema-mode";

    /** The literal {@code validate}. */
    private static final String VALIDATE = "validate";

    /** The literal {@code spring.jpa.hibernate.ddl-auto}. */
    private static final String SPRING_JPA_HIBERNATE_DDL_AUTO = "spring.jpa.hibernate.ddl-auto";

    /** The literal {@code create-drop}. */
    private static final String CREATE_DROP = "create-drop";

    /** The literal {@code ultima-nexus.persistence.open-in-view}. */
    private static final String KEY_OPEN_IN_VIEW = "ultima-nexus.persistence.open-in-view";

    /** The literal {@code true}. */
    private static final String TRUE = "true";

    /** The literal {@code 16}. */
    private static final String V_16 = "16";

    /** The literal {@code update}. */
    private static final String UPDATE = "update";

    /** System under test. */
    private final PersistenceRuntimeWrapperPostProcessor postProcessor = new PersistenceRuntimeWrapperPostProcessor();

    private MockEnvironment environment(final Map<String, Object> wrapped) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", wrapped));
        ConfigurationPropertySources.attach(environment);
        return environment;
    }

    @Test
    void shouldTranslateSchemaModeIntoDdlAuto() {

        final MockEnvironment environment = environment(Map.of(KEY_SCHEMA_MODE, VALIDATE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SPRING_JPA_HIBERNATE_DDL_AUTO)).isEqualTo(VALIDATE);
    }

    @Test
    void shouldTranslateCreateDropWithItsHyphen() {

        final MockEnvironment environment = environment(Map.of(KEY_SCHEMA_MODE, CREATE_DROP));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SPRING_JPA_HIBERNATE_DDL_AUTO)).isEqualTo(CREATE_DROP);
    }

    @Test
    void shouldTranslateOpenInViewAndBatchFetchSize() {

        final MockEnvironment environment
            = environment(Map.of(KEY_OPEN_IN_VIEW, TRUE, "ultima-nexus.persistence.batch-fetch-size", V_16));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JpaRuntimeDefaultsPostProcessor.OPEN_IN_VIEW_PROPERTY)).isEqualTo(TRUE);
        assertThat(environment.getProperty(JpaRuntimeDefaultsPostProcessor.BATCH_FETCH_SIZE_PROPERTY)).isEqualTo(V_16);
    }

    @Test
    void shouldYieldToTheNativeKeyWhenBothAreSet() {

        final MockEnvironment environment
            = environment(Map.of(KEY_SCHEMA_MODE, VALIDATE, SPRING_JPA_HIBERNATE_DDL_AUTO, UPDATE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SPRING_JPA_HIBERNATE_DDL_AUTO)).isEqualTo(UPDATE);
    }

    @Test
    void shouldBeatTheFrameworkDefaultWhenRunBeforeIt() {

        final MockEnvironment environment = environment(Map.of(KEY_OPEN_IN_VIEW, TRUE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());
        new JpaRuntimeDefaultsPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JpaRuntimeDefaultsPostProcessor.OPEN_IN_VIEW_PROPERTY)).isEqualTo(TRUE);
    }

    @Test
    void shouldContributeNothingWhenNoWrappedKeyIsSet() {

        final MockEnvironment environment = environment(Map.of());

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(
            environment.getPropertySources().contains(PersistenceRuntimeWrapperPostProcessor.PROPERTY_SOURCE_NAME))
            .isFalse();
    }

    @Test
    void shouldRunBeforeTheFrameworkDefaults() {

        assertThat(postProcessor.getOrder()).isLessThan(new JpaRuntimeDefaultsPostProcessor().getOrder());
    }
}
