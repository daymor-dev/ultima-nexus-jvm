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
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtReactiveAuthenticationManager;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;

/**
 * Wires JWT resource-server validation into the framework's opt-in reactive
 * {@link org.springframework.security.web.server.SecurityWebFilterChain}, the
 * peer of {@link JwtResourceServerConfig} for a WebFlux application.
 *
 * <p>
 * A reactive resource server resolves a {@link ReactiveJwtDecoder} and never
 * the servlet {@code JwtDecoder}, so a WebFlux application wired only by the
 * servlet configuration validates no token and answers every secured request
 * {@code 401} — with a decoder present and the chain installed, which makes
 * the cause invisible from the response alone.
 * </p>
 *
 * <p>
 * The roles-claim mapping is shared rather than duplicated: the same
 * {@link JwtAuthenticationConverter} the servlet side builds is adapted to
 * the reactive signature, so both stacks resolve the {@code hasAnyRole(...)}
 * rules emitted from {@code @Secured} from one definition.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JwtResourceServerConfig
 * @see    ServerHttpSecurityCustomizer
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass({
    ReactiveJwtDecoder.class, JwtAuthenticationConverter.class
})
public class ReactiveJwtResourceServerConfig {

    /**
     * Default reactive roles-claim converter, adapting the servlet converter
     * so both stacks map the same claim to the same authorities.
     *
     * @param  properties The bound configuration properties.
     * @return            The reactive roles-claim converter.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveJwtAuthenticationConverterAdapter ultimaNexusReactiveJwtAuthenticationConverter(
        final SecurityFilterChainProperties properties) {

        return new ReactiveJwtAuthenticationConverterAdapter(
            RolesClaimJwtAuthenticationConverter.forClaim(properties.jwt().rolesClaim()));
    }

    /**
     * Contributes JWT resource-server validation to the reactive chain when a
     * {@link ReactiveJwtDecoder} bean is present. When no decoder exists the
     * customizer is a no-op so the chain leaves authentication to the
     * application.
     *
     * @param  jwtDecoder   Optional reactive JWT decoder.
     * @param  jwtConverter The reactive roles-claim authority converter.
     * @param  properties   The bound configuration properties.
     * @return              The reactive resource-server customizer.
     */
    @Bean
    public ServerHttpSecurityCustomizer ultimaNexusReactiveJwtResourceServerCustomizer(
        final ObjectProvider<ReactiveJwtDecoder> jwtDecoder,
        final ReactiveJwtAuthenticationConverterAdapter jwtConverter, final SecurityFilterChainProperties properties) {

        final String cookieName = properties.jwt().bearerTokenCookie();

        return http -> {

            final ReactiveJwtDecoder decoder = jwtDecoder.getIfAvailable();

            if (decoder != null) {

                final JwtReactiveAuthenticationManager manager = new JwtReactiveAuthenticationManager(decoder);
                manager.setJwtAuthenticationConverter(jwtConverter);
                http.oauth2ResourceServer(oauth2 -> {

                    oauth2.jwt(jwt -> jwt.authenticationManager(manager));

                    if (cookieName != null && !cookieName.isBlank()) {

                        oauth2.bearerTokenConverter(new CookieBearerTokenConverter(cookieName));
                    }
                });
            }
        };
    }
}
