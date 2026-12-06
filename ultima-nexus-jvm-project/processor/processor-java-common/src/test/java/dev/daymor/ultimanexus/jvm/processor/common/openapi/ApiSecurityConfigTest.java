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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ApiSecurityConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiSecurityConfigTest {

    /** Scheme name expected on the BEARER_JWT enum constant. */
    private static final String BEARER_AUTH_NAME = "bearerAuth";

    @Test
    void shouldReturnInertDefaultWhenAnnotationAbsent() {

        final ApiSecurityConfig disabled = ApiSecurityConfig.disabled();

        assertThat(disabled.enabled()).isFalse();
        assertThat(disabled.schemes()).isEmpty();
        assertThat(disabled.defaultSchemeName()).isEmpty();
    }

    @Test
    void shouldExposeSchemeNamesViaEnumConstants() {

        assertThat(ApiSecurityConfig.Scheme.BEARER_JWT.schemeName()).isEqualTo(BEARER_AUTH_NAME);
        assertThat(ApiSecurityConfig.Scheme.BASIC.schemeName()).isEqualTo("basicAuth");
        assertThat(ApiSecurityConfig.Scheme.API_KEY_HEADER.schemeName()).isEqualTo("apiKeyHeader");
        assertThat(ApiSecurityConfig.Scheme.API_KEY_QUERY.schemeName()).isEqualTo("apiKeyQuery");
        assertThat(ApiSecurityConfig.Scheme.OAUTH2_CODE.schemeName()).isEqualTo("oauth2AuthorizationCode");
        assertThat(ApiSecurityConfig.Scheme.OAUTH2_CLIENT_CREDENTIALS.schemeName())
            .isEqualTo("oauth2ClientCredentials");
    }

    @Test
    void shouldDefensivelyCopySchemesList() {

        final List<ApiSecurityConfig.Scheme> source
            = new ArrayList<>(List.of(ApiSecurityConfig.Scheme.BEARER_JWT, ApiSecurityConfig.Scheme.BASIC));
        final ApiSecurityConfig config = new ApiSecurityConfig(true, source, BEARER_AUTH_NAME);

        source.add(ApiSecurityConfig.Scheme.API_KEY_HEADER);

        assertThat(config.schemes()).containsExactly(ApiSecurityConfig.Scheme.BEARER_JWT,
            ApiSecurityConfig.Scheme.BASIC);
        assertThatThrownBy(() -> config.schemes().add(ApiSecurityConfig.Scheme.OAUTH2_CODE))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectNullSchemes() {

        assertThatThrownBy(() -> new ApiSecurityConfig(true, null, BEARER_AUTH_NAME))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("schemes");
    }

    @Test
    void shouldRejectNullDefaultSchemeName() {

        assertThatThrownBy(() -> new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.BEARER_JWT), null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("defaultSchemeName");
    }
}
