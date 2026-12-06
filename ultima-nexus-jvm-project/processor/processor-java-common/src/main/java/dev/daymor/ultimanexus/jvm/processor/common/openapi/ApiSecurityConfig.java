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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.List;
import java.util.Objects;

/**
 * Application-wide OpenAPI security declaration resolved from the
 * {@code @ApiSecurity} annotation on the
 * {@code @SpringBootApplication} or {@code @GenerateApplication}
 * class. Vendor-neutral; the Spring-side emitter maps it to
 * {@code @SecurityScheme} annotations on the generated application
 * class and to per-operation {@code @SecurityRequirement}
 * annotations on every generated controller method whose entity
 * carries {@code @Secured}.
 *
 * <p>
 * {@link #disabled()} represents the zero-annotation baseline — no
 * {@code @SecurityScheme} is emitted and no per-operation
 * {@code @SecurityRequirement} is added even when an entity carries
 * {@code @Secured}. The framework's annotation processor warns at
 * compile time when {@code @Secured} is present somewhere in the
 * application but {@code @ApiSecurity} is missing.
 * </p>
 *
 * @param  enabled           {@code true} when {@code @ApiSecurity}
 *                           was present on the source class.
 * @param  schemes           the requested schemes in declaration
 *                           order — never empty when
 *                           {@code enabled} is {@code true}.
 * @param  defaultSchemeName the resolved scheme name to use as
 *                           the per-operation
 *                           {@code @SecurityRequirement}; empty
 *                           when {@code enabled} is {@code false}.
 * @author                   Malcolm Rozé
 * @see                      ApiSecurityResolver
 * @see                      ApiSecurityValidator
 * @since                    0.9.0
 */
public record ApiSecurityConfig(boolean enabled, List<Scheme> schemes, String defaultSchemeName) {

    /** Inert default returned when {@code @ApiSecurity} is absent. */
    public static final ApiSecurityConfig DISABLED = new ApiSecurityConfig(false, List.of(), "");

    /**
     * Canonical constructor performing null-validation and a
     * defensive copy of the list component.
     */
    public ApiSecurityConfig {

        Objects.requireNonNull(schemes, "schemes");
        Objects.requireNonNull(defaultSchemeName, "defaultSchemeName");
        schemes = List.copyOf(schemes);
    }

    /**
     * Returns the singleton baseline config used when no
     * {@code @ApiSecurity} annotation is present.
     *
     * @return the inert default config.
     */
    public static ApiSecurityConfig disabled() {

        return DISABLED;
    }

    /**
     * The supported authentication schemes, mirroring
     * {@code dev.daymor.ultimanexus.jvm.annotation.ApiSecurity.Scheme}
     * but kept vendor-neutral so processor-java-common stays free
     * of Spring or Swagger Core dependencies.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Scheme {

        /** HTTP {@code Bearer} authentication carrying a JSON Web Token. */
        BEARER_JWT("bearerAuth"),

        /** OAuth 2.0 Authorization Code flow. */
        OAUTH2_CODE("oauth2AuthorizationCode"),

        /** OAuth 2.0 Client Credentials flow. */
        OAUTH2_CLIENT_CREDENTIALS("oauth2ClientCredentials"),

        /** API key carried in a request header (default {@code X-API-Key}). */
        API_KEY_HEADER("apiKeyHeader"),

        /** API key carried in a query-string parameter (default {@code api_key}). */
        API_KEY_QUERY("apiKeyQuery"),

        /** HTTP {@code Basic} authentication. */
        BASIC("basicAuth");

        /** Conventional Swagger UI display name surfaced as the scheme key. */
        private final String schemeKey;

        Scheme(final String schemeKey) {

            this.schemeKey = schemeKey;
        }

        /**
         * The conventional OpenAPI scheme name used as the key in
         * the spec's {@code components.securitySchemes} block.
         *
         * @return the scheme name
         */
        public String schemeName() {

            return schemeKey;
        }
    }
}
