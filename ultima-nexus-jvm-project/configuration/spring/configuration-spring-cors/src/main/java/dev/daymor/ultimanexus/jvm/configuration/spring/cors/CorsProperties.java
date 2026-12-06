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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Spring-binding wrapper for the framework's application-wide CORS
 * policy.
 *
 * <p>
 * Bound from {@code ultima-nexus.cors.*} application properties and
 * applied through a single {@code CorsConfigurationSource} bean that
 * Spring MVC consults for every route. Per-environment policies are a
 * first-class case: keep the shared defaults in
 * {@code application.properties} and override the origin allow-list
 * per environment with a profile-specific source such as
 * {@code application-prod.properties}, letting Spring's relaxed
 * binding merge the two. No per-environment bean variant is needed.
 * </p>
 *
 * <p>
 * The auto-configuration is opt-in: it activates only when
 * {@link #enabled()} is {@code true}, which forces an application to
 * declare its intent before the framework starts answering preflight
 * requests with a cross-origin policy. Per-entity overrides remain
 * available through {@code @Secured(cors = @Cors(...))}.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.cors.enabled          = true
 * ultima-nexus.cors.allowed-origins  = https://app.example.com
 * ultima-nexus.cors.allowed-methods  = GET,POST,PUT,PATCH,DELETE
 * ultima-nexus.cors.allowed-headers  = *
 * ultima-nexus.cors.exposed-headers  = Location,ETag,Last-Modified
 * ultima-nexus.cors.allow-credentials = true
 * ultima-nexus.cors.max-age-seconds  = 1800
 * }
 *
 * @param  enabled          Master toggle. Default {@code false}: the
 *                          auto-config backs off entirely and no
 *                          framework CORS source is registered.
 * @param  allowedOrigins   Origins permitted to make cross-origin
 *                          requests. A single {@code "*"} entry
 *                          allows any origin; this cannot be combined
 *                          with {@link #allowCredentials()} per the
 *                          CORS specification. Default empty.
 * @param  allowedMethods   HTTP methods permitted cross-origin.
 *                          Default {@code GET, POST, PUT, PATCH,
 *                          DELETE, OPTIONS}.
 * @param  allowedHeaders   Request headers permitted cross-origin.
 *                          Default {@code "*"} — echo whatever the
 *                          browser asks for.
 * @param  exposedHeaders   Response headers exposed to the browser
 *                          (the framework emits {@code Location},
 *                          {@code ETag} and {@code Last-Modified} by
 *                          default so clients can read them).
 * @param  allowCredentials Whether {@code
 *                          Access-Control-Allow-Credentials: true} is
 *                          emitted. Default {@code false}. Cannot be
 *                          {@code true} when {@link #allowedOrigins()}
 *                          contains the {@code "*"} wildcard.
 * @param  maxAgeSeconds    Preflight cache lifetime in seconds emitted
 *                          as {@code Access-Control-Max-Age}. Default
 *                          1800 (30 minutes).
 * @author                  Malcolm Rozé
 * @see                     CorsAutoConfig
 * @since                   0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.cors")
public record CorsProperties(
    boolean enabled, @Nullable List<String> allowedOrigins, @Nullable List<String> allowedMethods,
    @Nullable List<String> allowedHeaders, @Nullable List<String> exposedHeaders, boolean allowCredentials,
    long maxAgeSeconds) {

    /** Wildcard token matching any origin or header. */
    public static final String WILDCARD = "*";

    /** Default preflight cache lifetime in seconds (30 minutes). */
    public static final long DEFAULT_MAX_AGE_SECONDS = 1800L;

    /** Default HTTP methods permitted cross-origin. */
    private static final List<String> DEFAULT_METHODS = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");

    /** Default request headers permitted cross-origin. */
    private static final List<String> DEFAULT_HEADERS = List.of(WILDCARD);

    /** Default response headers exposed to the browser. */
    private static final List<String> DEFAULT_EXPOSED_HEADERS = List.of("Location", "ETag", "Last-Modified");

    /** Threshold below which {@code maxAgeSeconds} is treated as absent. */
    private static final long ABSENT_MAX_AGE = 0L;

    /**
     * Compact constructor applying defaults when fields are absent
     * from the properties source and defensively copying the bound
     * lists.
     */
    public CorsProperties {

        allowedOrigins = copyOrEmpty(allowedOrigins);

        allowedMethods = copyOrDefault(allowedMethods, DEFAULT_METHODS);

        allowedHeaders = copyOrDefault(allowedHeaders, DEFAULT_HEADERS);

        exposedHeaders = copyOrDefault(exposedHeaders, DEFAULT_EXPOSED_HEADERS);

        if (maxAgeSeconds <= ABSENT_MAX_AGE) {

            maxAgeSeconds = DEFAULT_MAX_AGE_SECONDS;
        }
    }

    private static List<String> copyOrEmpty(final @Nullable List<String> source) {

        if (source == null) {

            return List.of();
        }

        return Collections.unmodifiableList(new ArrayList<>(source));
    }

    private static List<String> copyOrDefault(final @Nullable List<String> source, final List<String> fallback) {

        if (source == null || source.isEmpty()) {

            return fallback;
        }

        return Collections.unmodifiableList(new ArrayList<>(source));
    }
}
