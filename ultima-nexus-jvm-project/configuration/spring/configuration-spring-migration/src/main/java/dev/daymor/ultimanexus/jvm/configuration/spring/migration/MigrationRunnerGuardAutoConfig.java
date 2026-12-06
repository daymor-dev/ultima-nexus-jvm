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

import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Registers the {@link MigrationRunnerGuard}.
 *
 * <p>
 * No conditions on the tools themselves: the guard resolves them when it runs, after every auto-configuration has
 * registered its beans, so it needs no ordering against Spring Boot's Flyway or Liquibase configuration.
 * </p>
 *
 * {@snippet :
 * // Registered through AutoConfiguration.imports — no application code.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration
public class MigrationRunnerGuardAutoConfig {

    /**
     * Registers the guard.
     *
     * @param  beanFactory the application's bean factory.
     * @param  environment the application's environment.
     * @return             the guard.
     */
    @Bean
    public MigrationRunnerGuard ultimaNexusMigrationRunnerGuard(
        final ConfigurableListableBeanFactory beanFactory, final Environment environment) {

        // The application's class loader, not this module's: the tools are the application's dependencies.
        return new MigrationRunnerGuard(beanFactory, environment, beanFactory.getBeanClassLoader());
    }
}
