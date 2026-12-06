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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.grpc.server.security.RequestMapperConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.security.ProcedureAccessRule;
import dev.daymor.ultimanexus.jvm.application.contract.security.ProcedureSecurityContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ProcedureAccessRulesApplier}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ProcedureAccessRulesApplierTest {

    /** A read procedure. */
    private static final String GET_ORDER = "shop.OrderService/GetOrder";

    /** A write procedure. */
    private static final String CREATE_ORDER = "shop.OrderService/CreateOrder";

    /** Properties leaving unmatched procedures to require authentication, the default. */
    private static final SecurityFilterChainProperties DENY_UNMATCHED
        = new SecurityFilterChainProperties(true, null, null, null, null, null, false);

    /** Properties declaring unmatched procedures public. */
    private static final SecurityFilterChainProperties PERMIT_UNMATCHED
        = new SecurityFilterChainProperties(true, null, null, null, null, null, true);

    /** The Spring gRPC authorisation DSL. */
    @Mock
    private RequestMapperConfigurer requests;

    /** The matcher returned for a procedure. */
    @Mock
    private RequestMapperConfigurer.AuthorizedCall call;

    @Test
    void shouldGrantTheNamedRolesAsAuthoritiesWhenRuleNamesRoles() {

        given(requests.methods(CREATE_ORDER)).willReturn(call);
        final ProcedureSecurityContribution contribution
            = () -> List.of(new ProcedureAccessRule(CREATE_ORDER, List.of("CLERK", "MANAGER")));

        ProcedureAccessRulesApplier.apply(requests, List.of(contribution));

        then(call).should().hasAnyAuthority("ROLE_CLERK", "ROLE_MANAGER");
    }

    @Test
    void shouldRequireAuthenticationOnlyWhenRuleNamesNoRole() {

        given(requests.methods(GET_ORDER)).willReturn(call);
        final ProcedureSecurityContribution contribution = () -> List.of(new ProcedureAccessRule(GET_ORDER, List.of()));

        ProcedureAccessRulesApplier.apply(requests, List.of(contribution));

        then(call).should().authenticated();
    }

    @Test
    void shouldRequireAuthenticationForUnmatchedProceduresByDefault() {

        given(requests.allRequests()).willReturn(call);

        ProcedureAccessRulesApplier.applyCatchAll(requests, DENY_UNMATCHED);

        then(call).should().authenticated();
    }

    @Test
    void shouldPermitUnmatchedProceduresOnlyWhenDeclaredPublic() {

        given(requests.allRequests()).willReturn(call);

        ProcedureAccessRulesApplier.applyCatchAll(requests, PERMIT_UNMATCHED);

        then(call).should().permitAll();
    }
}
