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

import io.grpc.Attributes;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.grpc.server.autoconfigure.security.GrpcServerOAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.grpc.server.autoconfigure.security.GrpcServerSecurityAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.grpc.server.GrpcServerFactory;
import org.springframework.grpc.server.security.AuthenticationProcessInterceptor;
import org.springframework.grpc.server.security.GrpcSecurity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import dev.daymor.ultimanexus.jvm.application.contract.security.ProcedureAccessRule;
import dev.daymor.ultimanexus.jvm.application.contract.security.ProcedureSecurityContribution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link GrpcSecurityAutoConfig} and
 * {@link UnenforcedProcedureSecurityGuard}, driving the interceptor the
 * configuration builds with real Spring gRPC and Spring Security
 * collaborators and only the token decoder and the call mocked.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class GrpcSecurityAutoConfigTest {

    /** A read procedure of the secured service. */
    private static final String GET_ORDER = "shop.OrderService/GetOrder";

    /** A write procedure of the secured service. */
    private static final String CREATE_ORDER = "shop.OrderService/CreateOrder";

    /** A procedure no rule names. */
    private static final String UNLISTED = "shop.OtherService/Ping";

    /** The token a clerk presents. */
    private static final String CLERK_TOKEN = "clerk-token";

    /** The token an auditor presents. */
    private static final String AUDITOR_TOKEN = "auditor-token";

    /** The role that may read and write orders. */
    private static final String CLERK = "CLERK";

    /** The role that may only read orders. */
    private static final String AUDITOR = "AUDITOR";

    /** The framework interceptor's bean name. */
    private static final String INTERCEPTOR_BEAN = "ultimaNexusGrpcAuthenticationInterceptor";

    /** The metadata entry a bearer token travels in. */
    private static final Metadata.Key<String> AUTHORIZATION
        = Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    /** The property switching the framework's security off. */
    private static final String SECURITY_OFF = "ultima-nexus.security.filter-chain.enabled=false";

    /** The token decoder the resource server verifies with. */
    @Mock
    private JwtDecoder decoder;

    /** The call under authorisation. */
    @Mock
    private ServerCall<Object, Object> call;

    /** The next handler, reached only when the call is authorised. */
    @Mock
    private ServerCallHandler<Object, Object> next;

    /** The listener the next handler answers with. */
    @Mock
    private ServerCall.Listener<Object> listener;

    /** A message marshaller the descriptor needs and the interceptor never uses. */
    @Mock
    private MethodDescriptor.Marshaller<Object> marshaller;

    /** A native gRPC server, standing in for the one Spring Boot would build. */
    @Mock
    private GrpcServerFactory serverFactory;

    private ApplicationContextRunner runner() {

        final ProcedureSecurityContribution rules
            = () -> List.of(new ProcedureAccessRule(GET_ORDER, List.of(CLERK, AUDITOR)),
                new ProcedureAccessRule(CREATE_ORDER, List.of(CLERK)));

        return new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(GrpcServerSecurityAutoConfiguration.class,
                GrpcServerOAuth2ResourceServerAutoConfiguration.class, GrpcSecurityAutoConfig.class,
                UnenforcedProcedureSecurityGuard.class))
            .withBean(GrpcServerFactory.class, () -> serverFactory)
            .withBean(JwtDecoder.class, () -> decoder)
            .withBean(ProcedureSecurityContribution.class, () -> rules);
    }

    @Test
    void shouldReplaceSpringBootsResourceServerInterceptorWithTheFrameworkPolicy() {

        runner().run(context -> assertThat(context).getBeanNames(AuthenticationProcessInterceptor.class)
            .containsExactly(INTERCEPTOR_BEAN));
    }

    @Test
    void shouldBackOffWhenTheApplicationSuppliesItsOwnInterceptor() {

        runner().withUserConfiguration(OwnInterceptorConfig.class)
            .run(context -> assertThat(context).getBeanNames(AuthenticationProcessInterceptor.class)
                .containsExactly("ownInterceptor"));
    }

    @Test
    void shouldRefuseToStartWhenSecuredProceduresWouldGoUnenforced() {

        new ApplicationContextRunner().withPropertyValues(SECURITY_OFF)
            .withConfiguration(
                AutoConfigurations.of(GrpcSecurityAutoConfig.class, UnenforcedProcedureSecurityGuard.class))
            .withBean(ProcedureSecurityContribution.class,
                () -> () -> List.of(new ProcedureAccessRule(GET_ORDER, List.of())))
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("no gRPC security interceptor is registered"));
    }

    @Test
    void shouldReportUnauthenticatedWhenTheCallCarriesNoCredential() {

        given(call.getMethodDescriptor()).willReturn(descriptor(GET_ORDER));
        given(call.getAttributes()).willReturn(Attributes.EMPTY);

        runner().run(context -> assertThatThrownBy(
            () -> context.getBean(AuthenticationProcessInterceptor.class).interceptCall(call, new Metadata(), next))
            .isInstanceOf(AuthenticationException.class));
    }

    @Test
    void shouldReportPermissionDeniedWhenTheCallerLacksTheWriteRole() {

        given(call.getMethodDescriptor()).willReturn(descriptor(CREATE_ORDER));
        given(call.getAttributes()).willReturn(Attributes.EMPTY);
        given(decoder.decode(AUDITOR_TOKEN)).willReturn(jwt(AUDITOR_TOKEN, AUDITOR));

        runner().run(context -> assertThatThrownBy(() -> context.getBean(AuthenticationProcessInterceptor.class)
            .interceptCall(call, bearer(AUDITOR_TOKEN), next)).isInstanceOf(AccessDeniedException.class));
    }

    @Test
    void shouldAdmitTheCallWhenTheCallerHoldsTheWriteRole() {

        given(call.getMethodDescriptor()).willReturn(descriptor(CREATE_ORDER));
        given(call.getAttributes()).willReturn(Attributes.EMPTY);
        given(decoder.decode(CLERK_TOKEN)).willReturn(jwt(CLERK_TOKEN, CLERK));
        given(next.startCall(any(), any())).willReturn(listener);

        runner().run(context -> assertThat(
            context.getBean(AuthenticationProcessInterceptor.class).interceptCall(call, bearer(CLERK_TOKEN), next))
            .isNotNull());
    }

    @Test
    void shouldReportUnauthenticatedWhenAnUnlistedProcedureIsCalledAnonymously() {

        given(call.getMethodDescriptor()).willReturn(descriptor(UNLISTED));
        given(call.getAttributes()).willReturn(Attributes.EMPTY);

        runner().run(context -> assertThatThrownBy(
            () -> context.getBean(AuthenticationProcessInterceptor.class).interceptCall(call, new Metadata(), next))
            .isInstanceOf(AuthenticationException.class));
    }

    private MethodDescriptor<Object, Object> descriptor(final String procedure) {

        return MethodDescriptor.newBuilder(marshaller, marshaller)
            .setType(MethodDescriptor.MethodType.UNARY)
            .setFullMethodName(procedure)
            .build();
    }

    private static Metadata bearer(final String token) {

        final Metadata headers = new Metadata();
        headers.put(AUTHORIZATION, "Bearer " + token);
        return headers;
    }

    private static Jwt jwt(final String token, final String role) {

        return Jwt.withTokenValue(token).header("alg", "HS256").subject("alice").claim("roles", List.of(role)).build();
    }

    /**
     * An application taking over the gRPC policy with its own interceptor.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    static class OwnInterceptorConfig {

        /**
         * Returns the application's own interceptor.
         *
         * @param  grpc      Spring Boot's gRPC security builder.
         * @return           an interceptor denying everything.
         * @throws Exception propagated from the Spring gRPC builder.
         */
        @Bean
        @SuppressWarnings({
            "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
        })
        AuthenticationProcessInterceptor ownInterceptor(final GrpcSecurity grpc) throws Exception {

            return grpc.authorizeRequests(requests -> requests.allRequests().denyAll()).build();
        }
    }
}
