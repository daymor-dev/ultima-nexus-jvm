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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Application-wide OpenAPI security declaration. Opt-in. When
 * present on the {@code @SpringBootApplication} class (or on a
 * {@link GenerateApplication} container), the framework emits one
 * Swagger Core {@code @SecurityScheme} annotation per requested
 * {@link Scheme} so {@code springdoc-openapi} advertises the
 * available authentication mechanisms in the generated spec.
 *
 * <p>
 * Per operation, every method on a generated controller whose
 * entity carries {@link Secured} also receives a
 * {@code @SecurityRequirement} pointing at the
 * {@link #defaultScheme()} (or the first {@link #schemes()} entry
 * when {@code defaultScheme()} is empty).
 * </p>
 *
 * <p>
 * Auto-detection from Spring Security's {@code SecurityFilterChain}
 * is deliberately rejected as too brittle (multiple chains, custom
 * filters, OAuth2 resource-server variants). Declare what your API
 * actually exposes — the framework will not guess.
 * </p>
 *
 * {@snippet :
 * @ApiSecurity(schemes = { ApiSecurity.Scheme.BEARER_JWT })
 * @GenerateApplication
 * public final class AcmeApp { ... }
 * }
 *
 * @author Malcolm Rozé
 * @see    Secured
 * @see    ApiInfo
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ApiSecurity {

    /**
     * The authentication schemes exposed by the API. Each entry
     * becomes one {@code @SecurityScheme} annotation on the
     * generated application class.
     *
     * @return the requested schemes (default
     *         {@link Scheme#BEARER_JWT})
     */
    Scheme[] schemes() default {
        Scheme.BEARER_JWT
    };

    /**
     * The name of the scheme used as the
     * {@code @SecurityRequirement} on every generated operation
     * whose entity carries {@link Secured}. When empty, the
     * processor uses the {@link Scheme#schemeName() schemeName}
     * of the first {@link #schemes()} entry.
     *
     * <p>
     * Setting this attribute to a name not present in
     * {@link #schemes()} is a compile-time error.
     * </p>
     *
     * @return the chosen default scheme name, or empty for the
     *         first {@code schemes()} entry
     */
    String defaultScheme() default "";

    /**
     * Supported authentication schemes. Each enum constant carries
     * the conventional OpenAPI scheme name surfaced to clients —
     * spelled the way Swagger UI displays it.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    enum Scheme {

        /**
         * HTTP {@code Bearer} authentication carrying a JSON Web
         * Token. Emits {@code @SecurityScheme(type=HTTP,
         * scheme="bearer", bearerFormat="JWT")}.
         */
        BEARER_JWT("bearerAuth"),

        /**
         * OAuth 2.0 Authorization Code flow. Emits
         * {@code @SecurityScheme(type=OAUTH2, flows=@OAuthFlows(authorizationCode=...))}.
         * The authorization and token URLs are read at runtime from
         * {@code ultima-nexus.openapi.security.oauth2.authorization-url}
         * and {@code ultima-nexus.openapi.security.oauth2.token-url};
         * the annotation only declares the flow.
         */
        OAUTH2_CODE("oauth2AuthorizationCode"),

        /**
         * OAuth 2.0 Client Credentials flow. Emits
         * {@code @SecurityScheme(type=OAUTH2, flows=@OAuthFlows(clientCredentials=...))}.
         * The token URL is read at runtime from
         * {@code ultima-nexus.openapi.security.oauth2.token-url}.
         */
        OAUTH2_CLIENT_CREDENTIALS("oauth2ClientCredentials"),

        /**
         * API key carried in the {@code X-API-Key} request header.
         * Emits
         * {@code @SecurityScheme(type=APIKEY, in=HEADER)}.
         */
        API_KEY_HEADER("apiKeyHeader"),

        /**
         * API key carried in the {@code api_key} query-string
         * parameter. Emits
         * {@code @SecurityScheme(type=APIKEY, in=QUERY)}.
         */
        API_KEY_QUERY("apiKeyQuery"),

        /**
         * HTTP {@code Basic} authentication. Emits
         * {@code @SecurityScheme(type=HTTP, scheme="basic")}.
         */
        BASIC("basicAuth");

        /** Conventional Swagger UI display name surfaced as the scheme key. */
        private final String schemeKey;

        Scheme(final String schemeKey) {

            this.schemeKey = schemeKey;
        }

        /**
         * The conventional OpenAPI scheme name surfaced to clients
         * and used as the key in the spec's
         * {@code components.securitySchemes} block.
         *
         * @return the scheme name
         */
        public String schemeName() {

            return schemeKey;
        }
    }
}
