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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.Status;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link GrpcTenantInterceptor} and the {@link GrpcTenantResolver} strategies it applies.
 *
 * <p>
 * The service behind the interceptor is a recording handler: every point at which the generated service can run
 * (the start of the call, which runs a client-streaming procedure, and each listener callback, which runs a unary
 * or server-streaming one) records the tenant and the logging key it sees, so each case asserts what the service
 * saw and what the thread carries afterwards.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcTenantInterceptorTest {

    /** The tenant header the application is configured with, in its HTTP spelling. */
    private static final String HEADER_NAME = "X-Tenant-Id";

    /** The tenant header as gRPC metadata carries it: lower case. */
    private static final String WIRE_HEADER_NAME = "x-tenant-id";

    /** The claim naming the tenant in a token. */
    private static final String CLAIM_NAME = "tenant_id";

    /** The tenant a call names. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** A tenant left on a thread by unrelated work. */
    private static final String STALE = "stale";

    /** What a recorder notes when no tenant is bound. */
    private static final String NONE = "<none>";

    /** How long a callback on another thread may take. */
    private static final long WAIT_SECONDS = 5;

    /** A tenant a token names as a number. */
    private static final int NUMERIC_TENANT = 42;

    /** The points a call runs service code at: its start and four callbacks. */
    private static final int EVERY_POINT = 5;

    /** The metadata key the tenant travels under. */
    private static final Metadata.Key<String> TENANT_KEY
        = Metadata.Key.of(WIRE_HEADER_NAME, Metadata.ASCII_STRING_MARSHALLER);

    /** The per-thread tenant holder under test. */
    private final ThreadTenantContext tenantContext = new ThreadTenantContext();

    /** The per-thread logging context under test. */
    private final ThreadLoggingContext loggingContext = new ThreadLoggingContext();

    @AfterEach
    void clearThread() {

        tenantContext.clear();
        loggingContext.clear();
    }

    private GrpcTenantInterceptor headerInterceptor() {

        final TenantIdentifierResolver resolver
            = source -> Optional.ofNullable(source.header(HEADER_NAME)).filter(value -> !value.isBlank());
        return new GrpcTenantInterceptor(tenantContext, loggingContext, GrpcTenantResolver.header(resolver));
    }

    private GrpcTenantInterceptor tokenInterceptor(final @Nullable Map<String, Object> claims) {

        return new GrpcTenantInterceptor(tenantContext, loggingContext,
            GrpcTenantResolver.token(new FixedCaller(claims), CLAIM_NAME, HEADER_NAME));
    }

    private static Metadata naming(final @Nullable String tenant) {

        final Metadata headers = new Metadata();

        if (tenant != null) {

            headers.put(TENANT_KEY, tenant);
        }
        return headers;
    }

    private String seen() {

        return tenantContext.getCurrentTenant().map(Object::toString).orElse(NONE)
            + "/"
            + Optional.ofNullable(loggingContext.get(CorrelationKeys.TENANT_ID)).orElse(NONE);
    }

    private static void driveEveryCallback(final ServerCall.Listener<String> listener) {

        listener.onReady();
        listener.onMessage(ACME);
        listener.onHalfClose();
        listener.onComplete();
    }

    @Nested
    class HeaderStrategy {

        @Test
        void shouldBindTheNamedTenantAroundTheStartAndEveryCallback() {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);
            final ServerCall.Listener<String> listener
                = headerInterceptor().interceptCall(new RecordingCall(), naming(ACME), handler);

            driveEveryCallback(listener);

            assertThat(handler.seen()).hasSize(EVERY_POINT).containsOnly(ACME + "/" + ACME);
        }

        @Test
        void shouldLeaveTheThreadAsItFoundItAfterEachCallback() {

            final ServerCall.Listener<String> listener = headerInterceptor().interceptCall(new RecordingCall(),
                naming(ACME), new RecordingHandler(GrpcTenantInterceptorTest.this::seen));

            listener.onHalfClose();

            assertThat(seen()).isEqualTo(NONE + "/" + NONE);
        }

        @Test
        void shouldHideStaleTenantWhenTheCallNamesNone() {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);
            tenantContext.set(STALE);
            loggingContext.bind(CorrelationKeys.TENANT_ID, STALE);

            final ServerCall.Listener<String> listener
                = headerInterceptor().interceptCall(new RecordingCall(), naming(null), handler);
            listener.onHalfClose();

            assertThat(List.of(handler.seen(), List.of(seen())))
                .containsExactly(List.of(NONE + "/" + NONE, NONE + "/" + NONE), List.of(STALE + "/" + STALE));
        }

        @Test
        void shouldBindNoTenantWhenTheHeaderIsBlank() {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);

            headerInterceptor().interceptCall(new RecordingCall(), naming(" "), handler).onHalfClose();

            assertThat(handler.seen()).containsOnly(NONE + "/" + NONE);
        }

        @Test
        void shouldBindTheTenantWhenCallbackRunsOnAnotherThread() throws Exception {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);
            final ServerCall.Listener<String> listener
                = headerInterceptor().interceptCall(new RecordingCall(), naming(ACME), handler);

            try (ExecutorService executor = Executors.newSingleThreadExecutor()) {

                executor.submit(listener::onHalfClose).get(WAIT_SECONDS, TimeUnit.SECONDS);
            }

            assertThat(handler.seen()).containsExactly(ACME + "/" + ACME, ACME + "/" + ACME);
        }

        @Test
        void shouldBindTheTenantWhenTheCallIsCancelledAndReleaseItAfterwards() {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);
            final ServerCall.Listener<String> listener
                = headerInterceptor().interceptCall(new RecordingCall(), naming(ACME), handler);

            listener.onCancel();

            assertThat(List.of(handler.seen(), List.of(seen())))
                .containsExactly(List.of(ACME + "/" + ACME, ACME + "/" + ACME), List.of(NONE + "/" + NONE));
        }

        @Test
        void shouldReleaseTheTenantWhenTheServiceFails() {

            final ServerCall.Listener<String> listener
                = headerInterceptor().interceptCall(new RecordingCall(), naming(ACME), new RecordingHandler(() -> {

                    throw new IllegalStateException("boom");
                }, false));

            assertThatThrownBy(listener::onHalfClose).isInstanceOf(IllegalStateException.class);
            assertThat(seen()).isEqualTo(NONE + "/" + NONE);
        }

        @Test
        void shouldReadTheHeaderWhateverItsCaseInTheConfiguration() {

            final MetadataTenantResolutionSource source = new MetadataTenantResolutionSource(naming(ACME));

            assertThat(List.of(Optional.ofNullable(source.header(HEADER_NAME)),
                Optional.ofNullable(source.header(WIRE_HEADER_NAME))))
                .containsExactly(Optional.of(ACME), Optional.of(ACME));
        }

        @Test
        void shouldReadNoTenantWhenTheHeaderNameIsBinary() {

            final MetadataTenantResolutionSource source = new MetadataTenantResolutionSource(naming(ACME));

            assertThat(source.header(WIRE_HEADER_NAME + Metadata.BINARY_HEADER_SUFFIX)).isNull();
        }
    }

    @Nested
    class TokenStrategy {

        @Test
        void shouldBindTheTenantTheTokenNames() {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);

            tokenInterceptor(Map.of(CLAIM_NAME, ACME)).interceptCall(new RecordingCall(), naming(null), handler)
                .onHalfClose();

            assertThat(handler.seen()).containsOnly(ACME + "/" + ACME);
        }

        @Test
        void shouldBindTheTokenTenantWhenTheHeaderAgrees() {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);

            tokenInterceptor(Map.of(CLAIM_NAME, ACME)).interceptCall(new RecordingCall(), naming(ACME), handler)
                .onHalfClose();

            assertThat(handler.seen()).containsOnly(ACME + "/" + ACME);
        }

        @Test
        void shouldBindTheTenantWhenTheClaimIsNumeric() {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);

            tokenInterceptor(Map.of(CLAIM_NAME, NUMERIC_TENANT))
                .interceptCall(new RecordingCall(), naming(null), handler)
                .onHalfClose();

            assertThat(handler.seen()).containsOnly(NUMERIC_TENANT + "/" + NUMERIC_TENANT);
        }

        @Test
        void shouldRefuseWithoutStartingTheServiceWhenTheHeaderDisagrees() {

            final RecordingCall call = new RecordingCall();
            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);

            tokenInterceptor(Map.of(CLAIM_NAME, ACME)).interceptCall(call, naming(GLOBEX), handler).onHalfClose();

            assertThat(List.of(call.closedWith(), call.code(), handler.seen().size()))
                .containsExactly(Status.Code.PERMISSION_DENIED, GrpcTenant.Refused.TENANT_MISMATCH, 0);
        }

        @Test
        void shouldRefuseAnAuthenticatedCallerWhoseTokenNamesNoTenant() {

            final RecordingCall call = new RecordingCall();
            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);

            tokenInterceptor(Map.of("sub", "alice", CLAIM_NAME, List.of(ACME, GLOBEX))).interceptCall(call,
                naming(ACME), handler);

            assertThat(List.of(call.closedWith(), call.code(), handler.seen().size()))
                .containsExactly(Status.Code.PERMISSION_DENIED, GrpcTenant.Refused.TENANT_CLAIM_REQUIRED, 0);
        }

        @Test
        void shouldNeverTakeTheTenantFromTheHeaderOfAnAnonymousCall() {

            final RecordingHandler handler = new RecordingHandler(GrpcTenantInterceptorTest.this::seen);

            tokenInterceptor(null).interceptCall(new RecordingCall(), naming(ACME), handler).onHalfClose();

            assertThat(handler.seen()).containsOnly(NONE + "/" + NONE);
        }
    }
}
