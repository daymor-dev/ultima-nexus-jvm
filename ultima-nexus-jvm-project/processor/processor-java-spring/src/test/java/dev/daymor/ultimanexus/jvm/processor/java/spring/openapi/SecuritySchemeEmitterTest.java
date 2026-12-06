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

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecuritySchemeEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecuritySchemeEmitterTest {

    /** {@code SecuritySchemeType} fragment surfaced on every emitted annotation. */
    private static final String SECURITY_SCHEME_TYPE_FRAGMENT = "SecuritySchemeType";

    /** Scheme name expected on {@link ApiSecurityConfig.Scheme#BEARER_JWT}. */
    private static final String BEARER_AUTH_NAME = "bearerAuth";

    /** Common Javapoet rendering prefix for the {@code name} member; reused across assertions. */
    private static final String NAME_MEMBER_PREFIX = "name = \"";

    /** Common Javapoet rendering prefix for the {@code tokenUrl} member; reused across assertions. */
    private static final String TOKEN_URL_MEMBER_PREFIX = "tokenUrl = ";

    /** The authorization URL a deployment configures, resolved by springdoc when it renders the document. */
    private static final String AUTHORIZATION_URL_PROPERTY
        = "${ultima-nexus.openapi.security.oauth2.authorization-url:https://example.com/oauth2/authorize}";

    /** The token URL a deployment configures, resolved by springdoc when it renders the document. */
    private static final String TOKEN_URL_PROPERTY
        = "${ultima-nexus.openapi.security.oauth2.token-url:https://example.com/oauth2/token}";

    @Test
    void shouldReturnEmptyListForDisabledConfig() {

        assertThat(SecuritySchemeEmitter.build(ApiSecurityConfig.disabled())).isEmpty();
    }

    @Test
    void shouldEmitBearerJwtScheme() {

        final ApiSecurityConfig config
            = new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.BEARER_JWT), BEARER_AUTH_NAME);

        final List<AnnotationSpec> schemes = SecuritySchemeEmitter.build(config);
        assertThat(schemes).hasSize(1);
        final String rendered = schemes.get(0).toString();
        assertThat(rendered).contains(NAME_MEMBER_PREFIX + BEARER_AUTH_NAME + '"');
        assertThat(rendered).contains(SECURITY_SCHEME_TYPE_FRAGMENT + ".HTTP");
        assertThat(rendered).contains("scheme = \"bearer\"");
        assertThat(rendered).contains("bearerFormat = \"JWT\"");
    }

    @Test
    void shouldEmitBasicScheme() {

        final ApiSecurityConfig config
            = new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.BASIC), "basicAuth");

        final String rendered = SecuritySchemeEmitter.build(config).get(0).toString();
        assertThat(rendered).contains("scheme = \"basic\"");
        assertThat(rendered).doesNotContain("bearerFormat");
    }

    @Test
    void shouldEmitApiKeyHeaderSchemeWithDefaultHeaderName() {

        final ApiSecurityConfig config
            = new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.API_KEY_HEADER), "apiKeyHeader");

        final String rendered = SecuritySchemeEmitter.build(config).get(0).toString();
        assertThat(rendered).contains(SECURITY_SCHEME_TYPE_FRAGMENT + ".APIKEY");
        assertThat(rendered).contains("SecuritySchemeIn.HEADER");
        assertThat(rendered).contains("paramName = \"X-API-Key\"");
    }

    @Test
    void shouldEmitApiKeyQuerySchemeWithDefaultParamName() {

        final ApiSecurityConfig config
            = new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.API_KEY_QUERY), "apiKeyQuery");

        final String rendered = SecuritySchemeEmitter.build(config).get(0).toString();
        assertThat(rendered).contains("SecuritySchemeIn.QUERY");
        assertThat(rendered).contains("paramName = \"api_key\"");
    }

    @Test
    void shouldEmitOauthCodeSchemeWithAuthorizationCodeFlow() {

        final ApiSecurityConfig config
            = new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.OAUTH2_CODE), "oauth2AuthorizationCode");

        final String rendered = SecuritySchemeEmitter.build(config).get(0).toString();
        assertThat(rendered).contains(SECURITY_SCHEME_TYPE_FRAGMENT + ".OAUTH2");
        assertThat(rendered).contains("authorizationCode = @");
        assertThat(rendered).contains("authorizationUrl = \"" + AUTHORIZATION_URL_PROPERTY + "\"");
        assertThat(rendered).contains(TOKEN_URL_MEMBER_PREFIX + "\"" + TOKEN_URL_PROPERTY + "\"");
    }

    @Test
    void shouldEmitOauthClientCredentialsSchemeWithClientCredentialsFlow() {

        final ApiSecurityConfig config = new ApiSecurityConfig(true,
            List.of(ApiSecurityConfig.Scheme.OAUTH2_CLIENT_CREDENTIALS), "oauth2ClientCredentials");

        final String rendered = SecuritySchemeEmitter.build(config).get(0).toString();
        assertThat(rendered).contains("clientCredentials = @");
        assertThat(rendered).contains(TOKEN_URL_MEMBER_PREFIX);
        assertThat(rendered).doesNotContain("authorizationCode");
    }

    @Test
    void shouldEmitOneAnnotationPerDeclaredScheme() {

        final ApiSecurityConfig config = new ApiSecurityConfig(true,
            List.of(ApiSecurityConfig.Scheme.BEARER_JWT, ApiSecurityConfig.Scheme.API_KEY_HEADER), BEARER_AUTH_NAME);

        final List<AnnotationSpec> schemes = SecuritySchemeEmitter.build(config);
        assertThat(schemes).hasSize(2);
        assertThat(schemes.get(0).toString()).contains(NAME_MEMBER_PREFIX + BEARER_AUTH_NAME + '"');
        assertThat(schemes.get(1).toString()).contains("name = \"apiKeyHeader\"");
    }
}
