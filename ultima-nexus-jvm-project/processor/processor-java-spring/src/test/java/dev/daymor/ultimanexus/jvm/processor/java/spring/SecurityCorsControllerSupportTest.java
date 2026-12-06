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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityCorsControllerSupport}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityCorsControllerSupportTest {

    /** Cross-origin annotation FQN. */
    private static final String CROSS_ORIGIN_FQN = "@org.springframework.web.bind.annotation.CrossOrigin";

    /** Cross-origin annotation short name. */
    private static final String CROSS_ORIGIN_SHORT = "CrossOrigin";

    /** Origin used in the override test. */
    private static final String ORIGIN = "https://admin.example.com";

    @Test
    void shouldEmitNothingWhenSecurityDisabled() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("X");
        SecurityCorsControllerSupport.addCrossOriginIfNeeded(builder, SecurityConfig.disabled());

        assertThat(builder.build().toString()).doesNotContain(CROSS_ORIGIN_SHORT);
    }

    @Test
    void shouldEmitNothingWhenCorsInherits() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("X");
        SecurityCorsControllerSupport.addCrossOriginIfNeeded(builder, SecurityConfig.bare());

        assertThat(builder.build().toString()).doesNotContain(CROSS_ORIGIN_SHORT);
    }

    @Test
    void shouldEmitCrossOriginWithOriginsAndMethods() {

        final String post = "POST";
        final TypeSpec.Builder builder = TypeSpec.classBuilder("X");
        final SecurityConfig config
            = securedWithCors(new SecurityCorsConfig(List.of(ORIGIN), List.of("GET", post), List.of(), false));
        SecurityCorsControllerSupport.addCrossOriginIfNeeded(builder, config);

        final String emitted = builder.build().toString();
        assertThat(emitted).contains(CROSS_ORIGIN_FQN)
            .contains(ORIGIN)
            .contains("RequestMethod.GET")
            .contains("RequestMethod." + post);
    }

    @Test
    void shouldEmitAllowCredentialsAttributeWhenSet() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("X");
        final SecurityConfig config
            = securedWithCors(new SecurityCorsConfig(List.of(ORIGIN), List.of(), List.of(), true));
        SecurityCorsControllerSupport.addCrossOriginIfNeeded(builder, config);

        assertThat(builder.build().toString()).contains("allowCredentials").contains(ORIGIN);
    }

    private static SecurityConfig securedWithCors(final SecurityCorsConfig cors) {

        return new SecurityConfig(true, SecurityRoleMatrix.empty(), SecurityPreAuthConfig.none(), false,
            CsrfMode.DISABLED, cors, Map.of());
    }
}
