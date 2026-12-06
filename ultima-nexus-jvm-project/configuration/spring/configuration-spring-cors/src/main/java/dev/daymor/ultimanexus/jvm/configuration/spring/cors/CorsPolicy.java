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

import org.springframework.web.cors.CorsConfiguration;

/**
 * The cross-origin policy itself, independent of how any stack enforces it.
 *
 * <p>
 * The one thing the servlet and reactive configurations genuinely share. It is
 * a plain helper rather than a member of either — and rather than of the
 * auto-configuration — because both stacks' source types are unloadable on the
 * other's classpath: {@code CorsConfigurationSource} declares a method taking
 * {@code HttpServletRequest}, so naming it anywhere a reactive application
 * reaches fails the whole context before any condition can exclude it. Keeping
 * the policy here means there is still exactly one definition of it.
 * </p>
 *
 * {@snippet :
 *
 * CorsConfiguration policy = CorsPolicy.from(properties);
 * }
 *
 * @author Malcolm Rozé
 * @see    CorsAutoConfig
 * @since  0.9.0
 */
public final class CorsPolicy {

    private CorsPolicy() {

        // Not instantiable
    }

    /**
     * Maps the bound {@link CorsProperties} onto a {@link CorsConfiguration},
     * enforcing the credentials-plus-wildcard invariant at startup.
     *
     * <p>
     * The CORS specification forbids
     * {@code Access-Control-Allow-Credentials: true} together with a wildcard
     * origin. Surfacing that contradiction at startup makes a misconfigured
     * deployment fail fast instead of silently emitting an invalid preflight
     * response the browser rejects.
     * </p>
     *
     * @param  properties            the bound CORS configuration.
     * @return                       the application-wide base policy.
     * @throws IllegalStateException when {@code allow-credentials} is
     *                               {@code true} and the origin allow-list
     *                               contains the {@code "*"} wildcard.
     */
    public static CorsConfiguration from(final CorsProperties properties) {

        if (properties.allowCredentials() && properties.allowedOrigins().contains(CorsProperties.WILDCARD)) {

            throw new IllegalStateException(
                "ultima-nexus.cors.allow-credentials cannot be true together with a wildcard '*' "
                    + "origin — list explicit origins instead.");
        }

        final CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(properties.allowedOrigins());
        configuration.setAllowedMethods(properties.allowedMethods());
        configuration.setAllowedHeaders(properties.allowedHeaders());
        configuration.setExposedHeaders(properties.exposedHeaders());
        configuration.setAllowCredentials(properties.allowCredentials());
        configuration.setMaxAge(properties.maxAgeSeconds());
        return configuration;
    }
}
