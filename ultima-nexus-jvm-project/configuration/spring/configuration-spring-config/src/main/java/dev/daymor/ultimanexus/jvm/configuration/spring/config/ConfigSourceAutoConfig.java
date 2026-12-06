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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

import dev.daymor.ultimanexus.jvm.application.contract.config.ConfigSourcePort;

/**
 * Spring Boot auto-configuration that backs the neutral configuration port
 * with Spring's own environment.
 *
 * <p>
 * Registers the {@link Environment}-backed {@link ConfigSourcePort} so
 * application code reading configuration through the neutral contract sees
 * every source Spring has resolved — including a Config Server or Kubernetes
 * ConfigMaps imported through {@code spring.config.import} — with Spring's
 * documented precedence intact.
 * </p>
 *
 * <p>
 * The bean backs off when the application declares its own
 * {@link ConfigSourcePort}, so an application that wants to layer additional
 * sources (a vault, a database table) does so by supplying one bean rather
 * than by working around this one.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EnvironmentBackedConfigSource
 * @since  0.9.0
 */
@AutoConfiguration
public class ConfigSourceAutoConfig {

    /**
     * Registers the default {@link Environment}-backed configuration source.
     *
     * @param  environment the application's Spring environment.
     * @return             the default configuration source port.
     */
    @Bean
    @ConditionalOnMissingBean
    public ConfigSourcePort ultimaNexusConfigSource(final Environment environment) {

        return new EnvironmentBackedConfigSource(environment);
    }
}
