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

import java.util.function.Predicate;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.WebPathProperties;

/**
 * Mounts the application's REST controllers under the configured API prefix, so
 * the JSON API and the generated frontend never share a path.
 *
 * <p>
 * The prefix is applied through {@link PathMatchConfigurer#addPathPrefix} to
 * every {@link RestController} the application declares, but never to the
 * frontend (the htmx {@code @Controller} views and the Vaadin {@code @Route}
 * views carry no {@code @RestController}) and never to an infrastructure
 * controller that owns its own well-known path: a third-party API-serving
 * controller such as the OpenAPI document resource (whose {@code /v3/api-docs}
 * and the actuator endpoints must stay where their clients expect them), or one
 * of the framework's own operational controllers such as the async job-status
 * resource (which carries its own configurable path). Those controllers are
 * recognised by their package and excluded, so a caller reaches {@code /api/notes}
 * while the OpenAPI spec, the operational endpoints, and the frontend keep their
 * own roots.
 * </p>
 *
 * {@snippet :
 * PathMatchConfigurer configurer = new PathMatchConfigurer();
 * new ApiPrefixWebMvcConfigurer("/api").configurePathMatch(configurer);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebPathProperties
 * @since  0.9.0
 */
public final class ApiPrefixWebMvcConfigurer implements WebMvcConfigurer {

    /** The framework's own infrastructure package root, whose operational controllers own their paths. */
    private static final String FRAMEWORK_INFRA_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure";

    /** Package roots of API-serving controllers that own their paths and must not be prefixed. */
    private static final Predicate<String> INFRASTRUCTURE_CONTROLLER
        = packageName -> packageName.startsWith("org.springframework")
            || packageName.startsWith("org.springdoc")
            || packageName.startsWith(FRAMEWORK_INFRA_PACKAGE);

    /** The resolved API prefix to mount the application's REST controllers under. */
    private final String apiPrefix;

    /**
     * Creates the configurer for the given resolved API prefix.
     *
     * @param apiPrefix the path prefix the application's REST controllers mount
     *                  under; an empty value leaves them at the root
     */
    public ApiPrefixWebMvcConfigurer(final String apiPrefix) {

        this.apiPrefix = apiPrefix;
    }

    @Override
    public void configurePathMatch(final PathMatchConfigurer configurer) {

        if (apiPrefix.isEmpty()) {

            return;
        }
        configurer.addPathPrefix(apiPrefix, ApiPrefixWebMvcConfigurer::isApplicationRestController);
    }

    /**
     * Returns whether the given handler is an application REST controller the API
     * prefix applies to — a {@link RestController} outside the infrastructure
     * packages whose controllers own their own paths (the OpenAPI resource, the
     * actuator endpoints).
     *
     * @param  handlerType the controller class the handler mapping is inspecting
     * @return             {@code true} to mount the handler under the API prefix
     */
    static boolean isApplicationRestController(final Class<?> handlerType) {

        return handlerType.isAnnotationPresent(RestController.class)
            && !INFRASTRUCTURE_CONTROLLER.test(handlerType.getPackageName());
    }
}
