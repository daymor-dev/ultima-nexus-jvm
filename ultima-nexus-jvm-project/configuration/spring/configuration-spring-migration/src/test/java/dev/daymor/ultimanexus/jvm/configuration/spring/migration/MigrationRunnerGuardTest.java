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

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests for {@link MigrationRunnerGuard} and the analysis printed when it refuses to start. */
class MigrationRunnerGuardTest {

    /** Runner over the guard's auto-configuration, with Flyway on the classpath and nothing running it. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(MigrationRunnerGuardAutoConfig.class));

    @Test
    void shouldRefuseToStartWhenFlywayIsPresentButNothingRunsIt() {

        runner.run(context -> assertThat(context).hasFailed()
            .getFailure()
            .isInstanceOf(MigrationRunnerNotConfiguredException.class));
    }

    @Test
    void shouldStartWhenTheApplicationRunsFlyway() {

        runner.withUserConfiguration(FlywayRunnerConfig.class).run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldStartWhenTheApplicationSwitchesFlywayOff() {

        runner.withPropertyValues(MigrationProvider.FLYWAY.getEnabledProperty() + "=false")
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldStartWhenNoMigrationToolIsPresent() {

        runner.withClassLoader(new FilteredClassLoader(Flyway.class))
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldNameTheConnectionPropertiesWhenAnalysingTheFailure() {

        final MigrationRunnerNotConfiguredException failure
            = new MigrationRunnerNotConfiguredException(MigrationProvider.FLYWAY);

        final FailureAnalysis analysis = new MigrationRunnerNotConfiguredFailureAnalyzer().analyze(failure);

        assertThat(analysis).isNotNull();
        assertThat(analysis.getAction()).contains("spring.flyway.url", "spring.flyway.enabled=false");
    }

    @Configuration(proxyBeanMethods = false)
    static class FlywayRunnerConfig {

        @Bean
        Flyway flyway() {

            return Flyway.configure().load();
        }
    }
}
