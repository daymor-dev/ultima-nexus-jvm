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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.grpc.server.security.GrpcSecurity;

/**
 * Callback that contributes extra configuration to the framework's gRPC
 * security interceptor before its authorisation rules are installed.
 *
 * <p>
 * The gRPC peer of the HTTP chain's {@code HttpSecurityCustomizer}. Every
 * customizer bean runs, in {@code @Order}, before the framework adds its
 * per-procedure rules and its catch-all, so a rule a customizer adds ranks
 * first — the documented way to open a procedure the catch-all would
 * deny, such as the standard health service a load balancer probes
 * without a credential. The framework contributes one itself: the JWT
 * resource-server wiring, present whenever a {@code JwtDecoder} bean is.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * GrpcSecurityCustomizer openHealthChecks() {
 *
 *     return grpc -> grpc.authorizeRequests(requests -> requests.methods("grpc.health.v1.Health/*").permitAll());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcSecurityAutoConfig
 * @since  0.9.0
 */
@FunctionalInterface
public interface GrpcSecurityCustomizer {

    /**
     * Applies this customizer's configuration.
     *
     * <p>
     * Spring gRPC's builder methods declare {@code throws Exception}, so
     * this callback does too; the suppressions are scoped to that
     * vendor-API boundary.
     * </p>
     *
     * @param  grpc      the gRPC security builder.
     * @throws Exception propagated from the Spring gRPC builder.
     */
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    @SuppressFBWarnings("THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION")
    void customize(GrpcSecurity grpc) throws Exception;
}
