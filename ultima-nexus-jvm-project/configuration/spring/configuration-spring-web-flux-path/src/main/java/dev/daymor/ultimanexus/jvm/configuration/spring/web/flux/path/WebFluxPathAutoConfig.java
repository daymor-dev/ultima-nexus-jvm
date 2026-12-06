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
import org.springframework.web.reactive.config.WebFluxConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.WebPathProperties;

/**
 * Registers the reactive web-path configuration that keeps the REST API and the
 * generated frontend on distinct URL spaces.
 *
 * <p>
 * The reactive peer of the servlet-stack web-path auto-configuration. It binds
 * {@link WebPathProperties} and contributes an
 * {@link ApiPrefixWebFluxConfigurer} that mounts the application's reactive REST
 * controllers under the resolved API prefix (default {@code /api}). It applies
 * only to a reactive web application, so a mono-repo that offers both a servlet
 * and a reactive backend mounts its API on the same URL space either way.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.web.api-prefix = /api
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiPrefixWebFluxConfigurer
 * @see    WebPathProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass(WebFluxConfigurer.class)
@EnableConfigurationProperties(WebPathProperties.class)
public class WebFluxPathAutoConfig {

    /**
     * Registers the configurer that mounts the application's reactive REST
     * controllers under the resolved API prefix.
     *
     * @param  properties the resolved web-path properties.
     * @return            the API-prefix path configurer.
     */
    @Bean
    @ConditionalOnMissingBean
    public ApiPrefixWebFluxConfigurer ultimaNexusApiPrefixWebFluxConfigurer(final WebPathProperties properties) {

        return new ApiPrefixWebFluxConfigurer(properties.resolvedApiPrefix());
    }
}
