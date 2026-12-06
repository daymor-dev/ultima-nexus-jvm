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

package dev.daymor.ultimanexus.jvm.configuration.spring.export;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort;
import dev.daymor.ultimanexus.jvm.infrastructure.export.csv.CsvExportPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ExportAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExportAutoConfigTest {

    /** The runner exercising the export auto-configuration in isolation. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ExportAutoConfig.class));

    @Test
    void shouldRegisterTheCsvPortWhenItsModuleIsPresent() {

        runner.run(context -> assertThat(context.getBeansOfType(ExportPort.class).values())
            .anyMatch(port -> port.format() == ExportFormat.CSV));
    }

    @Test
    void shouldNotRegisterTheCsvPortWhenItsModuleIsAbsent() {

        runner.withClassLoader(new FilteredClassLoader(CsvExportPort.class))
            .run(context -> assertThat(context.getBeansOfType(ExportPort.class).values())
                .noneMatch(port -> port.format() == ExportFormat.CSV));
    }

    @Test
    void shouldBackOffWhenCustomRendererReplacesTheDefault() {

        runner.withUserConfiguration(CustomCsvConfig.class)
            .run(context -> assertThat(context).getBeanNames(ExportPort.class).containsExactly("customCsvPort"));
    }

    /**
     * Supplies a user-defined CSV renderer so the default backs off.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration
    static class CustomCsvConfig {

        /**
         * Contributes a user-tuned CSV renderer.
         *
         * @return the custom CSV port.
         */
        @Bean
        CsvExportPort customCsvPort() {

            return new CsvExportPort(';', false);
        }
    }
}
