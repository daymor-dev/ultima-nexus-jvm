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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/**
 * Wires JWT resource-server validation into the framework's opt-in
 * {@link org.springframework.security.web.SecurityFilterChain} when
 * Spring Security's OAuth2 resource-server support is on the
 * classpath.
 *
 * <p>
 * Isolated in its own {@code @ConditionalOnClass}-guarded
 * configuration so that {@link SecurityFilterChainAutoConfig} never
 * references an OAuth2 type directly: an application that enables the
 * filter chain without the resource-server library still starts, it
 * simply gets no JWT authentication (which it must then supply
 * itself). When the library is present and a {@link JwtDecoder} bean
 * exists, this configuration contributes an
 * {@link HttpSecurityCustomizer} that installs
 * {@code oauth2ResourceServer().jwt()} with a roles-claim authority
 * converter.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HttpSecurityCustomizer
 * @see    RolesClaimJwtAuthenticationConverter
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass({
    JwtDecoder.class, JwtAuthenticationConverter.class
})
public class JwtResourceServerConfig {

    /**
     * Default {@link JwtAuthenticationConverter} mapping the
     * configured roles claim to {@code ROLE_*} authorities so the
     * {@code hasAnyRole(...)} rules emitted from {@code @Secured}
     * resolve. Applications using a different token shape declare
     * their own converter bean to replace this one.
     *
     * @param  properties The bound configuration properties.
     * @return            The roles-claim converter.
     */
    @Bean
    @ConditionalOnMissingBean
    public JwtAuthenticationConverter ultimaNexusJwtAuthenticationConverter(
        final SecurityFilterChainProperties properties) {

        return RolesClaimJwtAuthenticationConverter.forClaim(properties.jwt().rolesClaim());
    }

    /**
     * Contributes JWT resource-server validation to the chain when a
     * {@link JwtDecoder} bean is present. When no decoder exists the
     * customizer is a no-op so the chain leaves authentication to the
     * application.
     *
     * @param  jwtDecoder   Optional JWT decoder.
     * @param  jwtConverter The roles-claim authority converter.
     * @param  properties   The bound configuration properties.
     * @return              The resource-server customizer.
     */
    @Bean
    public HttpSecurityCustomizer ultimaNexusJwtResourceServerCustomizer(
        final ObjectProvider<JwtDecoder> jwtDecoder, final JwtAuthenticationConverter jwtConverter,
        final SecurityFilterChainProperties properties) {

        final String cookieName = properties.jwt().bearerTokenCookie();

        return http -> {

            final JwtDecoder decoder = jwtDecoder.getIfAvailable();

            if (decoder != null) {

                http.oauth2ResourceServer(oauth2 -> {

                    oauth2.jwt(jwt -> jwt.decoder(decoder).jwtAuthenticationConverter(jwtConverter));

                    if (cookieName != null && !cookieName.isBlank()) {

                        oauth2.bearerTokenResolver(new CookieBearerTokenResolver(cookieName));
                    }
                });
            }
        };
    }
}
