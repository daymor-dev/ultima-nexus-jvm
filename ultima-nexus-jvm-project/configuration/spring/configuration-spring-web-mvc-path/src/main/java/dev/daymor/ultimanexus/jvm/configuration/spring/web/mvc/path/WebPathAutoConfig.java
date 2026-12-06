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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.path;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.WebPathProperties;

/**
 * Registers the web-path configuration that keeps the REST API and the generated
 * frontend on distinct URL spaces.
 *
 * <p>
 * The configuration binds {@link WebPathProperties} and contributes an
 * {@link ApiPrefixWebMvcConfigurer} that mounts the application's REST
 * controllers under the resolved API prefix (default {@code /api}). It applies
 * only to a servlet web application; the resolved prefix is the single source the
 * framework's security rules and hypermedia links read so all three surfaces
 * agree on where the API lives.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.web.api-prefix = /api
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiPrefixWebMvcConfigurer
 * @see    WebPathProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(WebMvcConfigurer.class)
@EnableConfigurationProperties(WebPathProperties.class)
public class WebPathAutoConfig {

    /**
     * Registers the configurer that mounts the application's REST controllers
     * under the resolved API prefix.
     *
     * @param  properties the resolved web-path properties.
     * @return            the API-prefix path configurer.
     */
    @Bean
    @ConditionalOnMissingBean
    public ApiPrefixWebMvcConfigurer ultimaNexusApiPrefixWebMvcConfigurer(final WebPathProperties properties) {

        return new ApiPrefixWebMvcConfigurer(properties.resolvedApiPrefix());
    }
}
