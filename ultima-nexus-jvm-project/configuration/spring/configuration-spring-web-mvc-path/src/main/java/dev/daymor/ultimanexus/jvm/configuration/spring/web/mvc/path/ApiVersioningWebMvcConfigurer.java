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

import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.ApiVersioningProperties;

/**
 * Translates {@code ultima-nexus.api-versioning.*} into Spring MVC's native API-version
 * resolvers.
 *
 * <p>
 * It registers the same resolvers Spring Boot registers for {@code spring.mvc.apiversion.use.*}, so
 * a consumer never writes the bracket-keyed {@code media-type-parameter[...]} property. It runs
 * ahead of Spring Boot's own configurer, which therefore wins where both set a single-valued
 * setting such as the default version.
 * </p>
 *
 * {@snippet :
 *
 * ApiVersioningWebMvcConfigurer configurer = new ApiVersioningWebMvcConfigurer(properties);
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiVersioningProperties
 * @since  0.9.0
 */
public class ApiVersioningWebMvcConfigurer implements WebMvcConfigurer, Ordered {

    /** The bound versioning properties. */
    private final ApiVersioningProperties properties;

    /**
     * Creates the configurer.
     *
     * @param properties the bound versioning properties.
     */
    public ApiVersioningWebMvcConfigurer(final ApiVersioningProperties properties) {

        this.properties = properties;
    }

    @Override
    public void configureApiVersioning(final ApiVersionConfigurer configurer) {

        configureResolvers(configurer, properties.use());
        configureSettings(configurer);
    }

    private static
        void configureResolvers(final ApiVersionConfigurer configurer, final ApiVersioningProperties.Use use) {

        if (use.header() != null) {

            configurer.useRequestHeader(use.header());
        }

        if (use.queryParameter() != null) {

            configurer.useQueryParam(use.queryParameter());
        }

        if (use.pathSegment() != null) {

            configurer.usePathSegment(use.pathSegment());
        }

        if (use.mediaType() != null) {

            configurer.useMediaTypeParameter(MediaType.valueOf(use.mediaType()), use.mediaTypeParameter());
        }
    }

    private void configureSettings(final ApiVersionConfigurer configurer) {

        if (!properties.supported().isEmpty()) {

            configurer.addSupportedVersions(properties.supported().toArray(String[]::new));
        }

        if (properties.defaultVersion() != null) {

            configurer.setDefaultVersion(properties.defaultVersion());
        }

        if (properties.required() != null) {

            configurer.setVersionRequired(properties.required());
        }

        if (properties.detectSupportedVersions() != null) {

            configurer.detectSupportedVersions(properties.detectSupportedVersions());
        }
    }

    @Override
    public int getOrder() {

        return 0;
    }
}
