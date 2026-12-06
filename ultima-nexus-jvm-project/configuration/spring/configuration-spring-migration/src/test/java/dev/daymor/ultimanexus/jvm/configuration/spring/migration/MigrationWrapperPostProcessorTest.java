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

package dev.daymor.ultimanexus.jvm.configuration.spring.migration;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MigrationWrapperPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationWrapperPostProcessorTest {

    /** The literal {@code true}. */
    private static final String TRUE = "true";

    /** The literal {@code ultima-nexus.migration.baseline-version}. */
    private static final String KEY_BASELINE_VERSION = "ultima-nexus.migration.baseline-version";

    /** The literal {@code 0}. */
    private static final String V_0 = "0";

    /** The literal {@code spring.flyway.baseline-version}. */
    private static final String SPRING_FLYWAY_BASELINE_VERSION = "spring.flyway.baseline-version";

    /** The literal {@code false}. */
    private static final String FALSE = "false";

    /** The literal {@code ultima-nexus.migration.liquibase.change-log}. */
    private static final String KEY_LIQUIBASE_CHANGE_LOG = "ultima-nexus.migration.liquibase.change-log";

    /** The literal {@code classpath:/db/master.xml}. */
    private static final String CLASSPATH_DB_MASTER_XML = "classpath:/db/master.xml";

    /** The literal {@code 5}. */
    private static final String V_5 = "5";

    /** System under test. */
    private final MigrationWrapperPostProcessor postProcessor = new MigrationWrapperPostProcessor();

    private MockEnvironment environment(final Map<String, Object> properties) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", properties));
        ConfigurationPropertySources.attach(environment);
        return environment;
    }

    @Test
    void shouldTranslateTheBaselineKeysIntoFlyway() {

        final MockEnvironment environment
            = environment(Map.of("ultima-nexus.migration.baseline-on-migrate", TRUE, KEY_BASELINE_VERSION, V_0));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.flyway.baseline-on-migrate")).isEqualTo(TRUE);
        assertThat(environment.getProperty(SPRING_FLYWAY_BASELINE_VERSION)).isEqualTo(V_0);
    }

    @Test
    void shouldTranslateTheLiquibaseKeys() {

        final MockEnvironment environment = environment(Map.of("ultima-nexus.migration.liquibase.enabled", FALSE,
            KEY_LIQUIBASE_CHANGE_LOG, CLASSPATH_DB_MASTER_XML));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.liquibase.enabled")).isEqualTo(FALSE);
        assertThat(environment.getProperty("spring.liquibase.change-log")).isEqualTo(CLASSPATH_DB_MASTER_XML);
    }

    @Test
    void shouldYieldToTheNativeKeyWhenBothAreSet() {

        final MockEnvironment environment
            = environment(Map.of(KEY_BASELINE_VERSION, V_0, SPRING_FLYWAY_BASELINE_VERSION, V_5));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SPRING_FLYWAY_BASELINE_VERSION)).isEqualTo(V_5);
    }

    @Test
    void shouldBeatTheGeneratedChangeLogDefault() {

        final MockEnvironment environment = environment(Map.of(KEY_LIQUIBASE_CHANGE_LOG, CLASSPATH_DB_MASTER_XML));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());
        new MigrationLocationPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(MigrationLocationPostProcessor.LIQUIBASE_CHANGELOG_PROPERTY))
            .isEqualTo(CLASSPATH_DB_MASTER_XML);
    }

    @Test
    void shouldContributeNothingWhenNoWrappedKeyIsSet() {

        final MockEnvironment environment = environment(Map.of());

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(MigrationWrapperPostProcessor.PROPERTY_SOURCE_NAME))
            .isFalse();
    }
}
