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

import java.util.List;

import io.grpc.BindableService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.grpc.server.GlobalServerInterceptor;
import org.springframework.grpc.server.security.AuthenticationProcessInterceptor;
import org.springframework.grpc.server.security.GrpcSecurity;

import dev.daymor.ultimanexus.jvm.application.contract.security.ProcedureSecurityContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties;

/**
 * Spring Boot auto-configuration that secures the gRPC server with the
 * framework's policy: callers authenticate with the same bearer tokens the
 * HTTP chain accepts, every {@code @Secured} entity's role matrix is
 * enforced per procedure, and anything no rule names is denied to an
 * anonymous caller.
 *
 * <p>
 * It registers Spring gRPC's {@link AuthenticationProcessInterceptor} as a
 * global server interceptor, built from Spring Boot's {@link GrpcSecurity}.
 * Each procedure of a secured entity's generated service is matched by its
 * full name and granted to the roles its operation reads from the entity's
 * matrix — reads to the read roles, writes to the write roles, deletes to
 * the delete roles — so a caller holding the wrong role is refused with
 * {@code PERMISSION_DENIED} and a caller holding no valid credential with
 * {@code UNAUTHENTICATED}, the gRPC peers of HTTP's 403 and 401. The
 * decision is taken before the request message is read, as the HTTP chain
 * decides before a body is parsed.
 * </p>
 *
 * <p>
 * The policy is application-wide and shares the HTTP chain's switches,
 * because an application that is secured is secured on every transport:
 * {@code ultima-nexus.security.filter-chain.enabled = false} removes both,
 * and {@code ultima-nexus.security.filter-chain.permit-unmatched-exchanges
 * = true} opens the procedures no rule names on both. The chain ends in a
 * requirement to be authenticated, so enabling it makes every procedure —
 * including those of entities that declare no roles — require a credential.
 * </p>
 *
 * <p>
 * An application that supplies its own {@link AuthenticationProcessInterceptor}
 * replaces this one and owns the whole gRPC policy. Registering first also
 * keeps Spring Boot's own resource-server interceptor from being considered
 * at all, which is what a single, framework-decided policy requires.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties — the same switches the HTTP chain reads
 * ultima-nexus.security.filter-chain.enabled                    = true
 * ultima-nexus.security.filter-chain.permit-unmatched-exchanges = false
 * ultima-nexus.security.filter-chain.jwt.signing-secret         = <at least 32 bytes>
 * }
 *
 * @author Malcolm Rozé
 * @see    ProcedureAccessRulesApplier
 * @see    GrpcSecurityCustomizer
 * @since  0.9.0
 */
@AutoConfiguration(
    afterName = "org.springframework.boot.grpc.server.autoconfigure.security.GrpcServerSecurityAutoConfiguration",
    beforeName = "org.springframework.boot.grpc.server.autoconfigure.security."
        + "GrpcServerOAuth2ResourceServerAutoConfiguration")
@EnableConfigurationProperties(SecurityFilterChainProperties.class)
@ConditionalOnClass({
    GrpcSecurity.class, BindableService.class
})
@ConditionalOnBean(GrpcSecurity.class)
@ConditionalOnProperty(
    prefix = "ultima-nexus.security.filter-chain",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@Import(GrpcJwtAuthenticationConfig.class)
public class GrpcSecurityAutoConfig {

    /**
     * Registers the framework's gRPC authentication and authorisation
     * interceptor.
     *
     * <p>
     * Customizers run first, so a rule one of them adds out-ranks the
     * per-procedure rules and the catch-all; the JWT resource-server wiring
     * arrives the same way. Spring gRPC's {@code build()} declares
     * {@code throws Exception}; the suppressions are scoped to that
     * vendor-API boundary.
     * </p>
     *
     * @param  grpc          Spring Boot's gRPC security builder.
     * @param  properties    the bound security properties shared with the
     *                       HTTP chain.
     * @param  contributions the per-procedure rules of every secured
     *                       entity's generated service.
     * @param  customizers   extra configuration applied before the rules.
     * @return               the interceptor every gRPC call passes through.
     * @throws Exception     propagated from the Spring gRPC builder; never
     *                       caught here.
     */
    @Bean
    @GlobalServerInterceptor
    @ConditionalOnMissingBean
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    public AuthenticationProcessInterceptor ultimaNexusGrpcAuthenticationInterceptor(
        final GrpcSecurity grpc, final SecurityFilterChainProperties properties,
        final List<ProcedureSecurityContribution> contributions,
        final ObjectProvider<GrpcSecurityCustomizer> customizers)
        throws Exception {

        for (final GrpcSecurityCustomizer customizer: customizers.orderedStream().toList()) {

            customizer.customize(grpc);
        }
        grpc.authorizeRequests(requests -> {

            ProcedureAccessRulesApplier.apply(requests, contributions);
            ProcedureAccessRulesApplier.applyCatchAll(requests, properties);
        });
        return grpc.build();
    }
}
