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

package dev.daymor.ultimanexus.jvm.configuration.spring.grpc.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.RolesClaimJwtAuthenticationConverter;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties;

/**
 * Authenticates gRPC calls with the bearer tokens the HTTP chain accepts.
 *
 * <p>
 * Isolated in its own {@code @ConditionalOnClass}-guarded configuration so
 * {@link GrpcSecurityAutoConfig} never references an OAuth2 type: an
 * application without the resource-server library still starts, and — as
 * over HTTP — then authenticates nobody, so the catch-all refuses every
 * call. When the library is present and a {@link JwtDecoder} bean exists,
 * the contributed customizer installs Spring gRPC's JWT resource server,
 * which reads the {@code authorization: Bearer} metadata entry.
 * </p>
 *
 * <p>
 * The decoder and the roles-claim converter are the HTTP chain's own: the
 * {@code JwtAuthenticationConverter} bean when the servlet chain defined
 * one, otherwise the same roles-claim mapping built from
 * {@code ultima-nexus.security.filter-chain.jwt.roles-claim}. A token
 * accepted over HTTP is therefore accepted over gRPC with the same roles.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GrpcSecurityAutoConfig
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass({
    JwtDecoder.class, JwtAuthenticationConverter.class
})
public class GrpcJwtAuthenticationConfig {

    /**
     * Contributes JWT resource-server authentication to the gRPC
     * interceptor when a {@link JwtDecoder} bean is present; a no-op
     * otherwise, leaving authentication to the application.
     *
     * {@snippet lang=properties :
     * # a matched encoder and decoder from one shared secret
     * ultima-nexus.security.filter-chain.jwt.signing-secret = <at least 32 bytes>
     * }
     *
     * @param  jwtDecoder   the optional token decoder.
     * @param  jwtConverter the optional roles-claim converter the HTTP chain
     *                      uses.
     * @param  properties   the bound security properties.
     * @return              the resource-server customizer.
     */
    @Bean
    public GrpcSecurityCustomizer ultimaNexusGrpcJwtAuthenticationCustomizer(
        final ObjectProvider<JwtDecoder> jwtDecoder, final ObjectProvider<JwtAuthenticationConverter> jwtConverter,
        final SecurityFilterChainProperties properties) {

        return grpc -> {

            final JwtDecoder decoder = jwtDecoder.getIfAvailable();

            if (decoder != null) {

                final JwtAuthenticationConverter converter = jwtConverter
                    .getIfAvailable(() -> RolesClaimJwtAuthenticationConverter.forClaim(properties.jwt().rolesClaim()));
                grpc.oauth2ResourceServer(resourceServer -> resourceServer
                    .jwt(jwt -> jwt.decoder(decoder).jwtAuthenticationConverter(converter)));
            }
        };
    }
}
