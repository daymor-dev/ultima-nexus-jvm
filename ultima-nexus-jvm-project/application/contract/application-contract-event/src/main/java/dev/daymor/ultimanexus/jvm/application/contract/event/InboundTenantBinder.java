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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Vendor-neutral seam re-establishing the publishing thread's tenant on
 * a message-driven consumer before it handles an inbound command.
 *
 * <p>
 * A broker consumer runs in a different process from the publisher, so
 * the tenant that produced the change is unknown to it until it reads
 * {@link EventMessage#tenant()}. This binder lets the message-driven
 * input adapter restore that tenant for the duration of the command
 * without the consumer module depending on the tenancy runtime: when
 * tenancy is present it contributes an implementation backed by the
 * tenant context; otherwise {@link #noop()} does nothing.
 * </p>
 *
 * <p>
 * {@link #bind(String)} returns an {@link AutoCloseable} scope: the
 * caller binds the tenant in a try-with-resources block so the binding
 * is cleared when the command completes, even on failure, so a pooled
 * consumer thread never carries one message's tenant into the next.
 * </p>
 *
 * {@snippet :
 *
 * try (InboundTenantBinder.Scope ignored = binder.bind(message.tenant())) {
 *
 *     dispatcher.onSave(message);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    EventMessage#tenant()
 * @since  0.9.0
 */
@FunctionalInterface
public interface InboundTenantBinder {

    /**
     * Binds {@code tenant} as the current thread's tenant for the
     * returned scope's lifetime; a {@code null} tenant binds nothing.
     *
     * @param  tenant the tenant id to bind, or {@code null} for none.
     * @return        the scope that clears the binding on
     *                {@link Scope#close()}.
     */
    Scope bind(@Nullable String tenant);

    /**
     * Returns a binder that does nothing — the default when the tenancy
     * runtime is absent.
     *
     * @return a no-op binder.
     */
    static InboundTenantBinder noop() {

        return tenant -> Scope.NONE;
    }

    /**
     * Returns a binder that, besides the tenant, binds the configured
     * principal for the command's duration.
     *
     * <p>
     * A principal nobody configured ({@link InboundPrincipal#configured()}) is
     * not bound. The principal is released before the tenant, the reverse of
     * the order they were bound in.
     * </p>
     *
     * {@snippet :
     *
     * InboundTenantBinder binder = tenantBinder.actingAs(principalBinder, new CliPrincipal("operator", Set.of()));
     * }
     *
     * @param  principalBinder the seam binding a principal into the security context, never {@code null}.
     * @param  principal       the principal the transport acts as, never {@code null}.
     * @return                 the combined binder.
     */
    default
        InboundTenantBinder actingAs(final InboundPrincipalBinder principalBinder, final InboundPrincipal principal) {

        Objects.requireNonNull(principalBinder, "principalBinder");
        Objects.requireNonNull(principal, "principal");

        if (!principal.configured()) {

            return this;
        }
        return tenant -> new CombinedScope(bind(tenant), principalBinder.bind(principal));
    }

    /**
     * The lifetime of a bound tenant on a consumer thread. Closing it
     * clears the binding.
     */
    @FunctionalInterface
    interface Scope extends AutoCloseable {

        /** A scope that holds nothing and clears nothing. */
        Scope NONE = () -> {

            // no tenant was bound
        };

        @Override
        void close();
    }
}
