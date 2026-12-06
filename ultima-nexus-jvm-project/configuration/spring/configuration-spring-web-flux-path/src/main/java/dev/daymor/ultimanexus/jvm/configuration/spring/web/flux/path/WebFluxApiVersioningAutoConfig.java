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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.flux.path;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.config.ApiVersionConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.ApiVersioningProperties;

/**
 * Registers the reactive translation of {@code ultima-nexus.api-versioning.*} into
 * Spring WebFlux's native API-version resolvers.
 *
 * <p>
 * The configurer does nothing for a key that is not set, so an application that leaves versioning
 * to the native {@code spring.webflux.apiversion.*} keys or to the generated configuration is
 * unaffected.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.api-versioning.use.media-type = application/vnd.application+json
 * ultima-nexus.api-versioning.supported = 2
 * ultima-nexus.api-versioning.default-version = 2
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiVersioningWebFluxConfigurer
 * @see    ApiVersioningProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass(ApiVersionConfigurer.class)
@EnableConfigurationProperties(ApiVersioningProperties.class)
public class WebFluxApiVersioningAutoConfig {

    /**
     * Registers the configurer that translates the wrapped keys into native resolvers.
     *
     * @param  properties the bound versioning properties.
     * @return            the API-versioning configurer.
     */
    @Bean
    @ConditionalOnMissingBean
    public ApiVersioningWebFluxConfigurer ultimaNexusApiVersioningWebFluxConfigurer(
        final ApiVersioningProperties properties) {

        return new ApiVersioningWebFluxConfigurer(properties);
    }
}
