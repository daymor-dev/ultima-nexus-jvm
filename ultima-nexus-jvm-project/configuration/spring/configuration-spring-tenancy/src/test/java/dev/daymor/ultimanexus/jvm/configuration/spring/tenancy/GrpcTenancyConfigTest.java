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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.grpc.Attributes;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.grpc.internal.ApplicationContextBeanLookupUtils;
import org.springframework.grpc.server.GlobalServerInterceptor;
import org.springframework.grpc.server.security.AuthenticationProcessInterceptor;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.grpc.GrpcErrorMapper;
import dev.daymor.ultimanexus.jvm.infrastructure.grpc.GrpcTenantInterceptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the tenancy runtime binds every gRPC call's tenant: the interceptor is registered as a
 * global server interceptor ordered after Spring gRPC's authentication, reads the configured tenant header from the
 * call's metadata, takes the tenant only from the validated token under claim resolution, and is absent from an
 * application without a gRPC server.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcTenancyConfigTest {

    /** Property enabling the tenancy runtime. */
    private static final String ENABLED = "ultima-nexus.tenancy.enabled=true";

    /** A tenant a call names. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** What the recording service notes when no tenant is bound. */
    private static final String NONE = "<none>";

    /** Property selecting claim resolution. */
    private static final String CLAIM_RESOLVER = "ultima-nexus.tenancy.resolver=CLAIM";

    /** The claim naming the tenant by default. */
    private static final String CLAIM = "tenant_id";

    /** Runner pre-loaded with the tenancy runtime and its collaborators. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withBean(LoggingContext.class, NoOpLoggingContext::new)
            .withPropertyValues(ENABLED);

    @Test
    void shouldRegisterTheInterceptorGloballyWhenGrpcIsPresent() {

        runner.run(
            context -> assertThat(globalInterceptors(context)).hasAtLeastOneElementOfType(GrpcTenantInterceptor.class));
    }

    @Test
    void shouldNotRegisterTheInterceptorWhenSpringGrpcIsAbsent() {

        runner.withClassLoader(new FilteredClassLoader(GlobalServerInterceptor.class))
            .run(context -> assertThat(context).doesNotHaveBean(GrpcTenantInterceptor.class));
    }

    @Test
    void shouldRunAfterAuthenticationSoTheTokenOfTheCallIsKnown() {

        runner.withUserConfiguration(AuthenticationConfig.class).run(context -> {

            final List<Class<?>> order = globalInterceptors(context).stream().<Class<?>>map(Object::getClass).toList();

            assertThat(order).containsExactly(AuthenticationProcessInterceptor.class, GrpcTenantInterceptor.class);
        });
    }

    @Test
    void shouldBindTheTenantOfTheConfiguredHeader() {

        runner.withPropertyValues("ultima-nexus.tenancy.header-name=X-Org").run(context -> {

            final Metadata headers = new Metadata();
            headers.put(Metadata.Key.of("x-org", Metadata.ASCII_STRING_MARSHALLER), ACME);

            assertThat(call(context, headers).seen()).containsExactly(ACME);
        });
    }

    @Test
    void shouldIgnoreTheHeaderUnderClaimResolutionWhenNobodyIsAuthenticated() {

        runner.withPropertyValues(CLAIM_RESOLVER)
            .withBean(SecurityContextAccessor.class, () -> new Caller(null))
            .run(context -> assertThat(call(context, naming(ACME)).seen()).containsExactly(NONE));
    }

    @Test
    void shouldBindTheTokenTenantUnderClaimResolution() {

        runner.withPropertyValues(CLAIM_RESOLVER)
            .withBean(SecurityContextAccessor.class, () -> new Caller(Map.of(CLAIM, ACME)))
            .run(context -> assertThat(call(context, naming(ACME)).seen()).containsExactly(ACME));
    }

    @Test
    void shouldRefuseTheCallWhenTheHeaderDisagreesWithTheToken() {

        runner.withPropertyValues(CLAIM_RESOLVER)
            .withBean(SecurityContextAccessor.class, () -> new Caller(Map.of(CLAIM, ACME)))
            .run(context -> {

                final Recording recording = call(context, naming(GLOBEX));

                assertThat(List.of(recording.seen().size(), recording.call().status(), recording.call().code()))
                    .containsExactly(0, Status.Code.PERMISSION_DENIED, "tenant_mismatch");
            });
    }

    @Test
    void shouldFailToStartWhenClaimResolutionHasNoCallerToReadTheTokenFrom() {

        runner.withPropertyValues(CLAIM_RESOLVER)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("SecurityContextAccessor"));
    }

    @Test
    void shouldFailToStartWhenTheTenantHeaderIsBinaryMetadata() {

        runner.withPropertyValues("ultima-nexus.tenancy.header-name=X-Tenant-Id-Bin")
            .run(context -> assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("-bin"));
    }

    private static List<ServerInterceptor> globalInterceptors(final AssertableApplicationContext context) {

        return ApplicationContextBeanLookupUtils.getBeansWithAnnotation(context, ServerInterceptor.class,
            GlobalServerInterceptor.class);
    }

    private static Metadata naming(final String tenant) {

        final Metadata headers = new Metadata();
        headers.put(Metadata.Key.of("x-tenant-id", Metadata.ASCII_STRING_MARSHALLER), tenant);
        return headers;
    }

    private static Recording call(final AssertableApplicationContext context, final Metadata headers) {

        final TenantContext tenantContext = context.getBean(TenantContext.class);
        final List<String> seen = new ArrayList<>();
        final ServerCallHandler<String, String> service = (serverCall, metadata) -> new ServerCall.Listener<>() {

            @Override
            public void onHalfClose() {

                seen.add(tenantContext.getCurrentTenant().map(Object::toString).orElse(NONE));
            }
        };
        final ClosingCall serverCall = new ClosingCall();

        context.getBean(GrpcTenantInterceptor.class).interceptCall(serverCall, headers, service).onHalfClose();
        return new Recording(List.copyOf(seen), serverCall);
    }

    /**
     * What a call's service saw, and how the call ended.
     *
     * @param seen the tenant the service saw on each callback.
     * @param call the call.
     */
    private record Recording(List<String> seen, ClosingCall call) {}

    @Configuration(proxyBeanMethods = false)
    static class AuthenticationConfig {

        @Bean
        @GlobalServerInterceptor
        AuthenticationProcessInterceptor authenticationInterceptor() {

            return new AuthenticationProcessInterceptor(authentication -> authentication,
                (metadata, attributes, method) -> null, null);
        }
    }

    /**
     * A caller with fixed claims.
     *
     * @param claims the caller's claims, {@code null} for nobody authenticated.
     */
    private record Caller(@Nullable Map<String, Object> claims) implements SecurityContextAccessor {

        @Override
        public Optional<Principal> currentPrincipal() {

            return Optional.ofNullable(claims).map(values -> new Principal("alice", "Alice", Set.of(), values));
        }

        @Override
        public boolean hasRole(final String role) {

            return false;
        }

        @Override
        public Set<String> currentRoles() {

            return Set.of();
        }
    }

    /** A server call recording how it was closed. */
    private static final class ClosingCall extends ServerCall<String, String> {

        /** The status the call was closed with. */
        private Status.@Nullable Code closedWith;

        /** The code the trailers carried. */
        private @Nullable String trailerCode;

        Status.@Nullable Code status() {

            return closedWith;
        }

        @Nullable
        String code() {

            return trailerCode;
        }

        @Override
        public void request(final int numMessages) {

            // The interceptor never asks for messages.
        }

        @Override
        public void sendHeaders(final Metadata headers) {

            // Nothing is sent.
        }

        @Override
        public void sendMessage(final String message) {

            // Nothing is sent.
        }

        @Override
        public void close(final Status closing, final Metadata trailers) {

            closedWith = closing.getCode();
            trailerCode = trailers.get(GrpcErrorMapper.CODE_KEY);
        }

        @Override
        public boolean isCancelled() {

            return false;
        }

        @Override
        public Attributes getAttributes() {

            return Attributes.EMPTY;
        }

        @Override
        public @Nullable MethodDescriptor<String, String> getMethodDescriptor() {

            return null;
        }
    }
}
