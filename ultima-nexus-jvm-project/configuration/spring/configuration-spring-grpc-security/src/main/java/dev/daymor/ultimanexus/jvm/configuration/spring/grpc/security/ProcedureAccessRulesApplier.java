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

import org.springframework.grpc.server.security.RequestMapperConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.security.ProcedureAccessRule;
import dev.daymor.ultimanexus.jvm.application.contract.security.ProcedureSecurityContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties;

/**
 * Translates the contributed per-procedure rules into Spring gRPC's
 * authorisation DSL.
 *
 * <p>
 * The gRPC peer of the HTTP chain's {@code EntitySecurityRulesApplier}.
 * Each rule becomes one {@code methods(procedure)} matcher: a rule naming
 * roles grants any of them, a rule naming none admits any authenticated
 * caller. The catch-all mirrors the HTTP chain's too — a procedure no rule
 * names requires authentication unless the application declared its
 * unmatched exchanges public, which is the one way to reach
 * {@code permitAll} and is never inferred.
 * </p>
 *
 * {@snippet :
 * grpc.authorizeRequests(requests -> {
 *
 *     ProcedureAccessRulesApplier.apply(requests, contributions);
 *     ProcedureAccessRulesApplier.applyCatchAll(requests, properties);
 * });
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcSecurityAutoConfig
 * @since  0.9.0
 */
public final class ProcedureAccessRulesApplier {

    /** The prefix Spring Security stores a role's authority under. */
    private static final String ROLE_PREFIX = "ROLE_";

    private ProcedureAccessRulesApplier() {

        // Not instantiable
    }

    /**
     * Installs one matcher per contributed procedure rule.
     *
     * @param requests      the Spring gRPC authorisation DSL.
     * @param contributions the contributed rules, one contribution per
     *                      secured service.
     */
    public static
        void apply(final RequestMapperConfigurer requests, final List<ProcedureSecurityContribution> contributions) {

        for (final ProcedureSecurityContribution contribution: contributions) {

            for (final ProcedureAccessRule rule: contribution.procedureAccessRules()) {

                applyRule(requests, rule);
            }
        }
    }

    /**
     * Installs the rule for every procedure no contribution named.
     *
     * @param requests   the Spring gRPC authorisation DSL.
     * @param properties the bound security properties, deciding whether an
     *                   unmatched procedure is public.
     */
    public static
        void applyCatchAll(final RequestMapperConfigurer requests, final SecurityFilterChainProperties properties) {

        if (properties.permitUnmatchedExchanges()) {

            requests.allRequests().permitAll();
        } else {

            requests.allRequests().authenticated();
        }
    }

    private static void applyRule(final RequestMapperConfigurer requests, final ProcedureAccessRule rule) {

        if (rule.anyAuthenticated()) {

            requests.methods(rule.procedure()).authenticated();
        } else {

            requests.methods(rule.procedure())
                .hasAnyAuthority(rule.roles().stream().map(role -> ROLE_PREFIX + role).toArray(String[]::new));
        }
    }
}
