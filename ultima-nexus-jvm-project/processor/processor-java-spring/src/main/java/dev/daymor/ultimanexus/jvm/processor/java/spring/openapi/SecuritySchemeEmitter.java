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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;

/**
 * Builds Swagger Core {@code @SecurityScheme} annotations from the
 * resolved {@link ApiSecurityConfig}. One annotation is emitted per
 * declared {@link ApiSecurityConfig.Scheme}; each is stamped onto
 * the generated application class so {@code springdoc-openapi}
 * registers the corresponding entry under the spec's
 * {@code components.securitySchemes} block.
 *
 * <p>
 * Returns an empty list when {@link ApiSecurityConfig#enabled()} is
 * {@code false} — no security metadata is added.
 * </p>
 *
 * <p>
 * OAuth 2.0 token and authorization URLs are environment-specific,
 * so they are not baked into the generated annotation: each is a
 * property placeholder {@code springdoc-openapi} resolves at runtime,
 * {@code ultima-nexus.openapi.security.oauth2.authorization-url} and
 * {@code ultima-nexus.openapi.security.oauth2.token-url}, falling back
 * to a placeholder URL. API-key schemes use the conventional
 * {@code X-API-Key} header and {@code api_key} query parameter.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiSecurityConfig
 * @since  0.9.0
 */
@Internal
public final class SecuritySchemeEmitter {

    /** Annotation member name for the OpenAPI scheme key. */
    private static final String NAME = "name";

    /** Annotation member name for the OpenAPI scheme type. */
    private static final String TYPE = "type";

    /** Annotation member name for the HTTP scheme keyword ({@code bearer}, {@code basic}). */
    private static final String SCHEME = "scheme";

    /** Annotation member name for the bearer token format hint. */
    private static final String BEARER_FORMAT = "bearerFormat";

    /** Annotation member name for the API-key location ({@code HEADER} / {@code QUERY}). */
    private static final String IN = "in";

    /** Annotation member name for the OAuth 2.0 flows block. */
    private static final String FLOWS = "flows";

    /** Annotation member name for the OAuth 2.0 authorization-code flow. */
    private static final String AUTHORIZATION_CODE = "authorizationCode";

    /** Annotation member name for the OAuth 2.0 client-credentials flow. */
    private static final String CLIENT_CREDENTIALS = "clientCredentials";

    /** Annotation member name for the OAuth 2.0 flow authorization URL. */
    private static final String AUTHORIZATION_URL = "authorizationUrl";

    /** Annotation member name for the OAuth 2.0 flow token URL. */
    private static final String TOKEN_URL = "tokenUrl";

    /** HTTP scheme keyword surfaced for {@link ApiSecurityConfig.Scheme#BEARER_JWT}. */
    private static final String BEARER = "bearer";

    /** HTTP scheme keyword surfaced for {@link ApiSecurityConfig.Scheme#BASIC}. */
    private static final String BASIC = "basic";

    /** Bearer-format hint surfaced on the BEARER_JWT scheme. */
    private static final String JWT = "JWT";

    /**
     * The authorization URL emitted on OAuth 2.0 schemes: a property
     * {@code springdoc-openapi} resolves when it renders the document,
     * with a placeholder URL for a deployment that sets none.
     */
    private static final String AUTHORIZATION_URL_PROPERTY
        = "${ultima-nexus.openapi.security.oauth2.authorization-url:https://example.com/oauth2/authorize}";

    /** The token URL emitted on OAuth 2.0 schemes (see {@link #AUTHORIZATION_URL_PROPERTY}). */
    private static final String TOKEN_URL_PROPERTY
        = "${ultima-nexus.openapi.security.oauth2.token-url:https://example.com/oauth2/token}";

    /** Conventional header name surfaced on the {@link ApiSecurityConfig.Scheme#API_KEY_HEADER} scheme. */
    private static final String API_KEY_HEADER_NAME = "X-API-Key";

    /** Conventional query-parameter name surfaced on the {@link ApiSecurityConfig.Scheme#API_KEY_QUERY} scheme. */
    private static final String API_KEY_QUERY_NAME = "api_key";

    /** {@code SecuritySchemeType.HTTP} enum constant name. */
    private static final String TYPE_HTTP = "HTTP";

    /** {@code SecuritySchemeType.APIKEY} enum constant name. */
    private static final String TYPE_APIKEY = "APIKEY";

    /** {@code SecuritySchemeType.OAUTH2} enum constant name. */
    private static final String TYPE_OAUTH2 = "OAUTH2";

    /** Annotation member name for the API-key parameter name (header / query string). */
    private static final String PARAM_NAME = "paramName";

    /** Format-string member literal used twice on every emitted {@code @SecurityScheme}. */
    private static final String ENUM_REF_FORMAT = "$T.$L";

    private SecuritySchemeEmitter() {

        // Not instantiable
    }

    /**
     * Builds the {@code @SecurityScheme} annotations for the
     * supplied config; returns an empty list when no application
     * security metadata should be emitted.
     *
     * @param  config the resolved API security config.
     * @return        the annotation specs to stamp on the
     *                generated application class — empty when
     *                {@link ApiSecurityConfig#enabled()} is
     *                {@code false}.
     */
    public static List<AnnotationSpec> build(final ApiSecurityConfig config) {

        if (!config.enabled()) {

            return List.of();
        }
        final List<AnnotationSpec> result = new ArrayList<>(config.schemes().size());

        for (final ApiSecurityConfig.Scheme scheme: config.schemes()) {

            result.add(buildScheme(scheme));
        }
        return List.copyOf(result);
    }

    private static AnnotationSpec buildScheme(final ApiSecurityConfig.Scheme scheme) {

        return switch (scheme) {

            case BEARER_JWT -> typedBuilder(scheme, TYPE_HTTP).addMember(SCHEME, "$S", BEARER)
                .addMember(BEARER_FORMAT, "$S", JWT)
                .build();
            case BASIC -> typedBuilder(scheme, TYPE_HTTP).addMember(SCHEME, "$S", BASIC).build();
            case API_KEY_HEADER -> typedBuilder(scheme, TYPE_APIKEY)
                .addMember(IN, ENUM_REF_FORMAT, SpringOpenApiClassNames.SECURITY_SCHEME_IN, "HEADER")
                .addMember(PARAM_NAME, "$S", API_KEY_HEADER_NAME)
                .build();
            case API_KEY_QUERY -> typedBuilder(scheme, TYPE_APIKEY)
                .addMember(IN, ENUM_REF_FORMAT, SpringOpenApiClassNames.SECURITY_SCHEME_IN, "QUERY")
                .addMember(PARAM_NAME, "$S", API_KEY_QUERY_NAME)
                .build();
            case OAUTH2_CODE
                -> typedBuilder(scheme, TYPE_OAUTH2).addMember(FLOWS, "$L", buildAuthorizationCodeFlows()).build();
            case OAUTH2_CLIENT_CREDENTIALS
                -> typedBuilder(scheme, TYPE_OAUTH2).addMember(FLOWS, "$L", buildClientCredentialsFlows()).build();
        };
    }

    private static
        AnnotationSpec.Builder typedBuilder(final ApiSecurityConfig.Scheme scheme, final String typeEnumConstant) {

        return AnnotationSpec.builder(SpringOpenApiClassNames.SECURITY_SCHEME)
            .addMember(NAME, "$S", scheme.schemeName())
            .addMember(TYPE, ENUM_REF_FORMAT, SpringOpenApiClassNames.SECURITY_SCHEME_TYPE, typeEnumConstant);
    }

    private static AnnotationSpec buildAuthorizationCodeFlows() {

        return AnnotationSpec.builder(SpringOpenApiClassNames.OAUTH_FLOWS)
            .addMember(AUTHORIZATION_CODE, "$L",
                AnnotationSpec.builder(SpringOpenApiClassNames.OAUTH_FLOW)
                    .addMember(AUTHORIZATION_URL, "$S", AUTHORIZATION_URL_PROPERTY)
                    .addMember(TOKEN_URL, "$S", TOKEN_URL_PROPERTY)
                    .build())
            .build();
    }

    private static AnnotationSpec buildClientCredentialsFlows() {

        return AnnotationSpec.builder(SpringOpenApiClassNames.OAUTH_FLOWS)
            .addMember(CLIENT_CREDENTIALS, "$L",
                AnnotationSpec.builder(SpringOpenApiClassNames.OAUTH_FLOW)
                    .addMember(TOKEN_URL, "$S", TOKEN_URL_PROPERTY)
                    .build())
            .build();
    }
}
