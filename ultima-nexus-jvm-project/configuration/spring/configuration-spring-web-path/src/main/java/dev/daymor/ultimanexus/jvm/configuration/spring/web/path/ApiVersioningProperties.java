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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.path;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The API-versioning configuration of an application — how a request names the API
 * version it wants — under the {@code ultima-nexus.api-versioning} prefix.
 *
 * <p>
 * Spring's native {@code spring.mvc.apiversion.use.media-type-parameter} setting is keyed by a
 * media type, so its property name needs the bracket form
 * {@code media-type-parameter[application/vnd.application+json]}; written as a dotted key, the
 * {@code /} and {@code +} are mangled and the context fails to start. This record states the same
 * choice with plain scalar keys, and the servlet and reactive auto-configurations translate it
 * into the native resolver. It is transport-neutral for the same reason {@link WebPathProperties}
 * is: both stacks read one definition.
 * </p>
 *
 * <p>
 * The wrapped keys are a convenience layer. The native {@code spring.mvc.apiversion.*} keys keep
 * working and win where both set the same single-valued setting (default version, required); the
 * resolvers of both are registered side by side.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.api-versioning.use.media-type = application/vnd.application+json
 * ultima-nexus.api-versioning.supported = 1,2
 * ultima-nexus.api-versioning.default-version = 2
 * }
 *
 * @param  use                     where a request carries the version.
 * @param  supported               the versions the application accepts.
 * @param  defaultVersion          the version assumed when a request names none.
 * @param  required                whether a request must name a version; unset keeps Spring's
 *                                 default.
 * @param  detectSupportedVersions whether the supported versions are read from the controller
 *                                 mappings; unset keeps Spring's default.
 * @author                         Malcolm Rozé
 * @see                            WebPathProperties
 * @since                          0.9.0
 */
@ConfigurationProperties(prefix = ApiVersioningProperties.PREFIX)
public record ApiVersioningProperties(
    @DefaultValue Use use, @DefaultValue List<String> supported, @Nullable String defaultVersion,
    @Nullable Boolean required, @Nullable Boolean detectSupportedVersions) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.api-versioning";

    /**
     * Canonical constructor; copies {@code supported} into an immutable list.
     *
     * @param use                     see record components.
     * @param supported               see record components.
     * @param defaultVersion          see record components.
     * @param required                see record components.
     * @param detectSupportedVersions see record components.
     */
    public ApiVersioningProperties {

        supported = List.copyOf(supported);
    }

    /**
     * Where a request carries the version, bound under {@code ultima-nexus.api-versioning.use.*}.
     * Every strategy left unset stays off; strategies that are set are additive.
     *
     * @param  header             the request header that carries the version, such as
     *                            {@code X-API-Version}.
     * @param  queryParameter     the query parameter that carries the version.
     * @param  pathSegment        the zero-based index of the path segment that carries the version.
     * @param  mediaType          the media type whose parameter carries the version, such as
     *                            {@code application/vnd.application+json}.
     * @param  mediaTypeParameter the name of the media-type parameter that carries the version;
     *                            defaults to {@code version}.
     * @author                    Malcolm Rozé
     * @since                     0.9.0
     */
    public record Use(
        @Nullable String header, @Nullable String queryParameter, @Nullable Integer pathSegment,
        @Nullable String mediaType, @DefaultValue("version") String mediaTypeParameter) {}
}
