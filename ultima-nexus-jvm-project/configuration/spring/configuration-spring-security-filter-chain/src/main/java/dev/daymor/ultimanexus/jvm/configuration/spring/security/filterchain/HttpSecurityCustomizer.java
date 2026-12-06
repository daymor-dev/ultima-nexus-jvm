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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

/**
 * Extension point applied to the framework's opt-in
 * {@code SecurityFilterChain} during assembly.
 *
 * <p>
 * The base chain installs the hardened defaults and the per-entity
 * {@code @Secured} authorisation rules but stays free of any
 * authentication-mechanism dependency. Each {@code HttpSecurityCustomizer}
 * bean contributes one additional aspect — for example JWT
 * resource-server validation — and is applied before
 * {@code HttpSecurity#build()}. Beans are kept independent of
 * optional vendor classes (OAuth2, LDAP, ...) so the base
 * auto-configuration loads even when those libraries are absent: the
 * customizer that needs them is itself guarded by a
 * {@code @ConditionalOnClass}.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * @ConditionalOnClass(JwtDecoder.class)
 * HttpSecurityCustomizer jwtResourceServerCustomizer(JwtDecoder decoder) {
 *
 *     return http -> http.oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.decoder(decoder)));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface HttpSecurityCustomizer {

    /**
     * Applies this customization to the security DSL builder.
     *
     * @param  http      The Spring Security DSL builder.
     * @throws Exception Propagated from the Spring Security DSL;
     *                   never caught by the caller.
     */
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    @SuppressFBWarnings("THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION")
    void customize(HttpSecurity http) throws Exception;
}
