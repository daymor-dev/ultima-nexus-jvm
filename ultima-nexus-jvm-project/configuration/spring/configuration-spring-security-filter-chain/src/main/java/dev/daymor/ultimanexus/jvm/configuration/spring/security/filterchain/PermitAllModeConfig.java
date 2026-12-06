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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Registers the resolved {@link PermitAllMode}, so a chain refuses a production profile when it is built.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ChainModeProperties.class)
class PermitAllModeConfig {

    /**
     * Resolves the mode from the chain's properties and the active profiles.
     *
     * @param  properties  the chain's properties.
     * @param  environment the environment whose profiles are inspected.
     * @return             the resolved mode.
     */
    @Bean
    PermitAllMode ultimaNexusPermitAllMode(final ChainModeProperties properties, final Environment environment) {

        return PermitAllMode.resolve(properties, environment);
    }
}
