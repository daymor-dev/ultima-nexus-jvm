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

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The web-path configuration of a generated application — where the REST API
 * mounts, separate from the frontend.
 *
 * <p>
 * The framework serves the JSON REST API and the generated frontend from one
 * deployable but on distinct URL spaces, so an API caller and a browser never
 * collide on a path. The API mounts under {@link #apiPrefix()} (default
 * {@code /api}); the frontend serves off it — the Vaadin views at the site root
 * and the htmx views under {@code /ui}. The prefix is an application URL-design
 * choice, applied at runtime to the REST controllers, the security rules, and the
 * hypermedia links from this single source, rather than a servlet-container
 * context-path (a deployment concern that would also pull the frontend under the
 * API path).
 * </p>
 *
 * <p>
 * This record is deliberately transport-neutral and carries no web-stack
 * dependency. Where the API mounts is the same decision on a servlet stack and a
 * reactive one, and several consumers that are not tied to either — the security
 * filter chain and the hypermedia link builder among them — need to read it. Were
 * it owned by one transport's module, every such consumer would drag that
 * transport onto the classpath, and an application built on the other stack would
 * be resolved as the wrong web-application type.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.web.api-prefix = /api
 * }
 *
 * @param  apiPrefix the path prefix the REST API mounts under, applied to REST
 *                   controllers, security rules, and hypermedia links; defaults to
 *                   {@code /api}. An empty value mounts the API at the root.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@ConfigurationProperties(prefix = WebPathProperties.PREFIX)
public record WebPathProperties(@Nullable String apiPrefix) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.web";

    /** The default REST API path prefix. */
    public static final String DEFAULT_API_PREFIX = "/api";

    /**
     * Returns the resolved REST API path prefix, defaulting to {@code /api}.
     *
     * <p>
     * A blank configured value resolves to the empty string, mounting the API at
     * the root; any other value is returned as configured.
     * </p>
     *
     * {@snippet :
     *
     * String prefix = properties.resolvedApiPrefix(); // "/api"
     * }
     *
     * @return the resolved API prefix; never {@code null}.
     */
    public String resolvedApiPrefix() {

        if (apiPrefix == null) {

            return DEFAULT_API_PREFIX;
        }

        if (apiPrefix.isBlank()) {

            return "";
        }
        return apiPrefix;
    }
}
