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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.List;
import java.util.Objects;

/**
 * Resolved per-entity Cross-Origin Resource Sharing (CORS)
 * configuration extracted from the nested {@code @Cors} attribute
 * of {@code @Secured}.
 *
 * <p>
 * Carries four immutable lists / flag mirroring the source
 * annotation's attributes. The {@link #inherit()} singleton is
 * returned when every attribute is left at its default — the
 * generated controller emits no {@code @CrossOrigin} and the
 * application-wide runtime CORS configuration handles every
 * request.
 * </p>
 *
 * {@snippet :
 *
 * SecurityCorsConfig inherit = SecurityCorsConfig.inherit();
 *
 * SecurityCorsConfig custom
 *     = new SecurityCorsConfig(List.of("https://admin.example.com"), List.of("GET", "POST"), List.of(), true);
 *
 * if (custom.overridesRuntime()) {
 *
 *     // emit @CrossOrigin on the generated controller
 * }
 * }
 *
 * @param  origins          the allowed origins; empty inherits
 *                          from the runtime configuration
 * @param  methods          the allowed HTTP methods; empty inherits
 * @param  headers          the allowed request headers; empty
 *                          inherits
 * @param  allowCredentials whether the browser may include
 *                          credentials on the cross-origin request
 * @author                  Malcolm Rozé
 * @see                     dev.daymor.ultimanexus.jvm.annotation.Cors
 * @since                   0.9.0
 */
public record SecurityCorsConfig(
    List<String> origins, List<String> methods, List<String> headers, boolean allowCredentials) {

    /** Shared inherit-everything configuration returned by {@link #inherit()}. */
    private static final SecurityCorsConfig INHERIT = new SecurityCorsConfig(List.of(), List.of(), List.of(), false);

    /**
     * Canonical constructor performing null-validation and
     * defensively copying the string lists.
     *
     * @param origins          the allowed origins
     * @param methods          the allowed HTTP methods
     * @param headers          the allowed request headers
     * @param allowCredentials whether to allow credentials
     */
    public SecurityCorsConfig {

        Objects.requireNonNull(origins, "origins");
        Objects.requireNonNull(methods, "methods");
        Objects.requireNonNull(headers, "headers");
        origins = List.copyOf(origins);
        methods = List.copyOf(methods);
        headers = List.copyOf(headers);
    }

    /**
     * Returns the inherit-everything configuration — every list is
     * empty and credentials are disallowed. The generated
     * controller emits no per-entity {@code @CrossOrigin}.
     *
     * @return the shared inherit configuration
     */
    public static SecurityCorsConfig inherit() {

        return INHERIT;
    }

    /**
     * Returns {@code true} when at least one attribute differs
     * from the inherit default — i.e. the generated controller
     * must emit a per-entity {@code @CrossOrigin} that overlays
     * the runtime configuration on its routes.
     *
     * @return {@code true} when this configuration overrides the
     *         runtime CORS configuration
     */
    public boolean overridesRuntime() {

        return !origins.isEmpty() || !methods.isEmpty() || !headers.isEmpty() || allowCredentials;
    }

    /**
     * Returns {@code true} when {@link #allowCredentials()} is
     * {@code true} and {@link #origins()} contains a wildcard
     * (typically {@code "*"}). The combination is a Spring 7
     * runtime error and the resolver surfaces it at compile time.
     *
     * @return {@code true} for the invalid credentials+wildcard
     *         pairing
     */
    public boolean hasInvalidCredentialsWildcardPair() {

        return allowCredentials && origins.contains("*");
    }
}
