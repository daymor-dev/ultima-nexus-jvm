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

import java.util.Objects;
import java.util.function.Supplier;

import io.grpc.ForwardingServerCallListener;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Server interceptor that binds each gRPC call's tenant for the whole life of the call, the gRPC peer of the HTTP
 * transport's tenant filter.
 *
 * <p>
 * The tenant is decided once, when the call starts, by a {@link GrpcTenantResolver}. A gRPC call is not confined to
 * one thread: the procedure of a client- or bidirectional-streaming call runs when the call starts, a unary or
 * server-streaming one when the request is complete, and each later message, readiness signal, cancellation and
 * completion arrives as a callback that may run on any of the server's threads. The decided tenant is therefore
 * bound onto the {@link TenantContext}, and onto the {@link LoggingContext} as {@link CorrelationKeys#TENANT_ID
 * tenant.id}, around the start of the call and around every one of those callbacks, and the thread is handed back
 * as it was found afterwards, also when the procedure fails. A call that names no tenant runs every callback with
 * no tenant bound, so it never inherits one left on a pooled thread, and a tenant-scoped store refuses its work
 * with {@code INVALID_ARGUMENT}. A refused call is closed with {@code PERMISSION_DENIED} before its procedure
 * starts.
 * </p>
 *
 * <p>
 * The interceptor must run after the call's authentication when the resolver reads the authenticated caller.
 * </p>
 *
 * {@snippet :
 *
 * ServerInterceptor tenancy = new GrpcTenantInterceptor(tenantContext, loggingContext,
 *     GrpcTenantResolver.header(new HeaderTenantIdentifierResolver("X-Tenant-Id")));
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcTenantResolver
 * @since  0.9.0
 */
public final class GrpcTenantInterceptor implements ServerInterceptor {

    /** The per-thread tenant holder the call's tenant is bound into. */
    private final TenantContext tenantContext;

    /** The logging context the tenant id is bound onto. */
    private final LoggingContext loggingContext;

    /** The strategy deciding the call's tenant. */
    private final GrpcTenantResolver resolver;

    /**
     * Creates the interceptor.
     *
     * @param tenantContext  the per-thread tenant holder.
     * @param loggingContext the logging context the tenant id is bound onto.
     * @param resolver       the strategy deciding each call's tenant.
     */
    public GrpcTenantInterceptor(
        final TenantContext tenantContext, final LoggingContext loggingContext, final GrpcTenantResolver resolver) {

        this.tenantContext = Objects.requireNonNull(tenantContext, "tenantContext");
        this.loggingContext = Objects.requireNonNull(loggingContext, "loggingContext");
        this.resolver = Objects.requireNonNull(resolver, "resolver");
    }

    @Override
    public <Q, R> ServerCall.Listener<Q> interceptCall(
        final ServerCall<Q, R> call, final Metadata headers, final ServerCallHandler<Q, R> next) {

        return switch (resolver.resolve(headers)) {

            case final GrpcTenant.Refused refused -> {

                call.close(refused.status(), refused.trailers());
                yield new ServerCall.Listener<>() {};
            }
            case final GrpcTenant.Bound bound -> start(bound.tenant(), call, headers, next);
            case final GrpcTenant.Unbound ignored -> start(null, call, headers, next);
        };
    }

    private <Q, R> ServerCall.Listener<Q> start(
        final @Nullable String tenant, final ServerCall<Q, R> call, final Metadata headers,
        final ServerCallHandler<Q, R> next) {

        final Binding binding = new Binding(tenant);
        return new BoundListener<>(binding.call(() -> next.startCall(call, headers)), binding);
    }

    /** One call's tenant, bound around each piece of the call's work. */
    private final class Binding {

        /** The call's tenant, {@code null} for none. */
        private final @Nullable String tenant;

        Binding(final @Nullable String tenant) {

            this.tenant = tenant;
        }

        void run(final Runnable work) {

            call(() -> {

                work.run();
                return null;
            });
        }

        <T> T call(final Supplier<T> work) {

            final Object previousTenant = tenantContext.getCurrentTenant().orElse(null);
            final String previousLogged = loggingContext.get(CorrelationKeys.TENANT_ID);

            bind(tenant, tenant);

            try {

                return work.get();
            } finally {

                bind(previousTenant, previousLogged);
            }
        }

        private void bind(final @Nullable Object boundTenant, final @Nullable String loggedTenant) {

            if (boundTenant == null) {

                tenantContext.clear();
            } else {

                tenantContext.set(boundTenant);
            }

            if (loggedTenant == null) {

                loggingContext.unbind(CorrelationKeys.TENANT_ID);
            } else {

                loggingContext.bind(CorrelationKeys.TENANT_ID, loggedTenant);
            }
        }
    }

    /**
     * Runs every callback of a call with the call's tenant bound.
     *
     * @param <Q> the request message type.
     */
    private static final class BoundListener<Q>
        extends ForwardingServerCallListener.SimpleForwardingServerCallListener<Q> {

        /** The call's tenant. */
        private final GrpcTenantInterceptor.Binding binding;

        BoundListener(final ServerCall.Listener<Q> delegate, final GrpcTenantInterceptor.Binding binding) {

            super(delegate);
            this.binding = binding;
        }

        @Override
        public void onMessage(final Q message) {

            binding.run(() -> super.onMessage(message));
        }

        @Override
        public void onHalfClose() {

            binding.run(super::onHalfClose);
        }

        @Override
        public void onCancel() {

            binding.run(super::onCancel);
        }

        @Override
        public void onComplete() {

            binding.run(super::onComplete);
        }

        @Override
        public void onReady() {

            binding.run(super::onReady);
        }
    }
}
